// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.edgequery.state;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.EdgeQueryEventType;
import com.sconnect.server.common.data.edgequery.EdgeQueryObject;
import com.sconnect.server.common.data.edgequery.EdgeQueryObjectKey;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.edgequery.processor.EdgeQueryProcessor;
import com.sconnect.server.edgequery.processor.EdgeQueryProducer;
import com.sconnect.server.edgequery.util.EdgeQueryMapper;
import com.sconnect.server.edgequery.util.VersionsStore;
import com.sconnect.server.gen.transport.TransportProtos.EdgeQueryEventMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.PartitionedQueueConsumerManager;
import com.sconnect.server.queue.common.consumer.QueueConsumerManager;
import com.sconnect.server.queue.common.state.KafkaQueueStateService;
import com.sconnect.server.queue.discovery.DiscoveryService;
import com.sconnect.server.queue.discovery.QueueKey;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.edgequery.EdgeQueryConfig;
import com.sconnect.server.queue.edgequery.EdgeQueryExecutors;
import com.sconnect.server.queue.edgequery.KafkaEdgeQueryComponent;
import com.sconnect.server.queue.edgequery.KafkaEdgeQueryQueueFactory;
import com.sconnect.server.queue.kafka.KafkaAdmin;
import com.sconnect.server.queue.kafka.ScKafkaConsumerTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@KafkaEdgeQueryComponent
@Slf4j
public class KafkaEdgeQueryStateService implements EdgeQueryStateService {

    private final EdgeQueryConfig config;
    private final EdgeQueryPartitionService partitionService;
    private final KafkaEdgeQueryQueueFactory queueFactory;
    private final DiscoveryService discoveryService;
    private final EdgeQueryExecutors edgeQueryExecutors;
    private final EdgeQueryMapper mapper;
    private final TopicService topicService;
    private final KafkaAdmin kafkaAdmin;
    @Autowired
    @Lazy
    private EdgeQueryProcessor edgeQueryProcessor;

    private PartitionedQueueConsumerManager<ScProtoQueueMsg<ToEdgeQueryMsg>> stateConsumer;
    private KafkaQueueStateService<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<ToEdgeQueryMsg>> queueStateService;
    private QueueConsumerManager<ScProtoQueueMsg<ToEdgeQueryMsg>> eventsToBackupConsumer;
    private EdgeQueryProducer stateProducer;
    private VersionsStore versionsStore;

    private final AtomicInteger stateReadCount = new AtomicInteger();
    private final AtomicInteger eventsReadCount = new AtomicInteger();

    private boolean ready = false;

    @Override
    public void init(PartitionedQueueConsumerManager<ScProtoQueueMsg<ToEdgeQueryMsg>> eventConsumer, List<PartitionedQueueConsumerManager<?>> otherConsumers) {
        versionsStore = new VersionsStore(config.getVersionsCacheTtl());
        stateConsumer = PartitionedQueueConsumerManager.<ScProtoQueueMsg<ToEdgeQueryMsg>>create()
                .queueKey(new QueueKey(ServiceType.EDGEQUERY, config.getStateTopic()))
                .topic(topicService.buildTopicName(config.getStateTopic()))
                .pollInterval(config.getPollInterval())
                .msgPackProcessor((msgs, consumer, consumerKey, config) -> {
                    for (ScProtoQueueMsg<ToEdgeQueryMsg> queueMsg : msgs) {
                        try {
                            ToEdgeQueryMsg msg = queueMsg.getValue();
                            edgeQueryProcessor.process(msg, false);
                            if (stateReadCount.incrementAndGet() % 100000 == 0) {
                                log.info("[state] Processed {} msgs", stateReadCount.get());
                            }
                        } catch (Exception e) {
                            log.error("Failed to process message: {}", queueMsg, e);
                        }
                    }
                    consumer.commit();
                })
                .consumerCreator((config, tpi) -> queueFactory.createEdgeQueryStateConsumer())
                .queueAdmin(queueFactory.getEdgeQueryQueueAdmin())
                .consumerExecutor(edgeQueryExecutors.getConsumersExecutor())
                .taskExecutor(edgeQueryExecutors.getConsumerTaskExecutor())
                .scheduler(edgeQueryExecutors.getScheduler())
                .uncaughtErrorHandler(edgeQueryProcessor.getErrorHandler())
                .build();

        ScKafkaConsumerTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>> eventsToBackupKafkaConsumer = queueFactory.createEdgeQueryEventsToBackupConsumer();
        eventsToBackupConsumer = QueueConsumerManager.<ScProtoQueueMsg<ToEdgeQueryMsg>>builder()
                .name("edgeQuery-events-to-backup-consumer")
                .pollInterval(config.getPollInterval())
                .msgPackProcessor((msgs, consumer) -> {
                    for (ScProtoQueueMsg<ToEdgeQueryMsg> queueMsg : msgs) {
                        if (consumer.isStopped()) {
                            return;
                        }
                        try {
                            ToEdgeQueryMsg msg = queueMsg.getValue();
                            log.trace("Processing message: {}", msg);

                            if (msg.hasEventMsg()) {
                                EdgeQueryEventMsg eventMsg = msg.getEventMsg();
                                ObjectType objectType = ObjectType.valueOf(eventMsg.getObjectType());
                                EdgeQueryObject object = mapper.deserialize(objectType, eventMsg.getData().toByteArray(), true);
                                EdgeQueryEventType eventType = EdgeQueryEventType.valueOf(eventMsg.getEventType());

                                if (eventMsg.hasVersion()) {
                                    EdgeQueryObjectKey objectKey = mapper.getKey(object);
                                    if (!versionsStore.isNew(objectKey, eventMsg.getVersion(), eventType, eventMsg.getVersionsResetOnDelete())) {
                                        continue;
                                    }
                                }

                                TenantId tenantId = getTenantId(msg);
                                String key = object.stringKey();
                                log.trace("[{}] Saving to backup [{}] [{}] [{}]", tenantId, objectType, eventType, key);
                                stateProducer.send(tenantId, objectType, object.stringKey(), msg);

                                int count = eventsReadCount.incrementAndGet();
                                if (count % 100000 == 0) {
                                    log.info("[events-to-backup] Processed {} msgs", count);
                                }
                            }
                        } catch (Throwable t) {
                            log.error("Failed to process message: {}", queueMsg, t);
                        }
                    }
                    consumer.commit();
                })
                .consumerCreator(() -> eventsToBackupKafkaConsumer)
                .consumerExecutor(edgeQueryExecutors.getConsumersExecutor())
                .threadPrefix("edgeQuery-events-to-backup")
                .build();

        stateProducer = EdgeQueryProducer.builder()
                .producer(queueFactory.createEdgeQueryStateProducer())
                .partitionService(partitionService)
                .build();

        queueStateService = KafkaQueueStateService.<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<ToEdgeQueryMsg>>builder()
                .eventConsumer(eventConsumer)
                .stateConsumer(stateConsumer)
                .otherConsumers(otherConsumers)
                .eventsStartOffsetsProvider(() -> {
                    // taking start offsets for events topics from the events-to-backup consumer group,
                    // since eventConsumer doesn't use consumer group management and thus offset tracking
                    // (because we need to be able to consume the same topic-partition by multiple instances)
                    Map<String, Long> offsets = new HashMap<>();
                    try {
                        kafkaAdmin.getConsumerGroupOffsets(eventsToBackupKafkaConsumer.getGroupId())
                                .forEach((topicPartition, offsetAndMetadata) -> {
                                    offsets.put(topicPartition.topic(), offsetAndMetadata.offset());
                                });
                    } catch (Exception e) {
                        log.error("Failed to get consumer group offsets for {}", eventsToBackupKafkaConsumer.getGroupId(), e);
                    }
                    return offsets;
                })
                .build();
    }

    @Override
    public void process(Set<TopicPartitionInfo> partitions) {
        if (queueStateService.getPartitions().isEmpty()) {
            Set<TopicPartitionInfo> allPartitions = IntStream.range(0, config.getPartitions())
                    .mapToObj(partition -> TopicPartitionInfo.builder()
                            .topic(topicService.buildTopicName(config.getEventsTopic()))
                            .partition(partition)
                            .build())
                    .collect(Collectors.toSet());
            eventsToBackupConsumer.subscribe(allPartitions);
            eventsToBackupConsumer.launch();
        }
        queueStateService.update(new QueueKey(ServiceType.EDGEQUERY), partitions, () -> {
            ready = true;
            discoveryService.setReady(true);
        });
    }

    @Override
    public void save(TenantId tenantId, ObjectType type, String key, EdgeQueryEventType eventType, ToEdgeQueryMsg msg) {
        // do nothing here, backup is done by events consumer
    }

    @Override
    public boolean isReady() {
        return ready;
    }

    private TenantId getTenantId(ToEdgeQueryMsg edgeQueryMsg) {
        return TenantId.fromUUID(new UUID(edgeQueryMsg.getTenantIdMSB(), edgeQueryMsg.getTenantIdLSB()));
    }

    @Override
    public void stop() {
        stateConsumer.stop();
        stateConsumer.awaitStop();
        eventsToBackupConsumer.stop();
        stateProducer.stop();
        versionsStore.shutdown();
    }

}
