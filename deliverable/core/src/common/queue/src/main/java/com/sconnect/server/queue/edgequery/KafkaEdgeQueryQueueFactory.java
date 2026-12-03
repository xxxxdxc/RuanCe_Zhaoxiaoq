// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.edgequery;

import org.springframework.stereotype.Component;
import com.sconnect.server.common.stats.StatsFactory;
import com.sconnect.server.common.stats.StatsType;
import com.sconnect.server.gen.transport.TransportProtos.FromEdgeQueryMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.ScQueueHandler;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.PartitionedQueueResponseTemplate;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.kafka.ScKafkaAdmin;
import com.sconnect.server.queue.kafka.ScKafkaConsumerStatsService;
import com.sconnect.server.queue.kafka.ScKafkaConsumerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaProducerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaSettings;
import com.sconnect.server.queue.kafka.ScKafkaTopicConfigs;

import java.util.concurrent.atomic.AtomicInteger;

@Component
@KafkaEdgeQueryComponent
public class KafkaEdgeQueryQueueFactory implements EdgeQueryQueueFactory {

    private final ScKafkaSettings kafkaSettings;
    private final ScKafkaAdmin edgeQueryEventsAdmin;
    private final ScKafkaAdmin edgeQueryRequestsAdmin;
    private final ScKafkaAdmin edgeQueryStateAdmin;
    private final EdgeQueryConfig edgeQueryConfig;
    private final EdgeQueryExecutors edgeQueryExecutors;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScKafkaConsumerStatsService consumerStatsService;
    private final TopicService topicService;
    private final StatsFactory statsFactory;

    private final AtomicInteger consumerCounter = new AtomicInteger();

    public KafkaEdgeQueryQueueFactory(ScKafkaSettings kafkaSettings, ScKafkaTopicConfigs topicConfigs,
                                 EdgeQueryConfig edgeQueryConfig, EdgeQueryExecutors edgeQueryExecutors, ScServiceInfoProvider serviceInfoProvider,
                                 ScKafkaConsumerStatsService consumerStatsService, TopicService topicService,
                                 StatsFactory statsFactory) {
        this.edgeQueryEventsAdmin = new ScKafkaAdmin(kafkaSettings, topicConfigs.getEdgeQueryEventsConfigs());
        this.edgeQueryRequestsAdmin = new ScKafkaAdmin(kafkaSettings, topicConfigs.getEdgeQueryRequestsConfigs());
        this.edgeQueryStateAdmin = new ScKafkaAdmin(kafkaSettings, topicConfigs.getEdgeQueryStateConfigs());
        this.kafkaSettings = kafkaSettings;
        this.edgeQueryConfig = edgeQueryConfig;
        this.edgeQueryExecutors = edgeQueryExecutors;
        this.serviceInfoProvider = serviceInfoProvider;
        this.consumerStatsService = consumerStatsService;
        this.topicService = topicService;
        this.statsFactory = statsFactory;
    }

    @Override
    public ScKafkaConsumerTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryEventsConsumer() {
        return createEdgeQueryMsgConsumer(edgeQueryConfig.getEventsTopic(),
                "edgeQuery-events-" + consumerCounter.getAndIncrement() + "-consumer-" + serviceInfoProvider.getServiceId(),
                null, // not using consumer group management, offsets from the edgeQuery-events-to-backup-consumer-group are used (see KafkaEdgeQueryStateService)
                false, edgeQueryEventsAdmin);
    }

    @Override
    public ScKafkaConsumerTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryEventsToBackupConsumer() {
        return createEdgeQueryMsgConsumer(edgeQueryConfig.getEventsTopic(),
                "edgeQuery-events-to-backup-consumer-" + serviceInfoProvider.getServiceId(),
                "edgeQuery-events-to-backup-consumer-group",
                false, edgeQueryEventsAdmin);
    }

    @Override
    public ScKafkaConsumerTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryStateConsumer() {
        return createEdgeQueryMsgConsumer(edgeQueryConfig.getStateTopic(),
                "edgeQuery-state-" + consumerCounter.getAndIncrement() + "-consumer-" + serviceInfoProvider.getServiceId(),
                null, // not using consumer group management
                true, edgeQueryStateAdmin);
    }

    public ScKafkaConsumerTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryMsgConsumer(String topic, String clientId, String group, boolean readFullAndStop, ScKafkaAdmin admin) {
        return ScKafkaConsumerTemplate.<ScProtoQueueMsg<ToEdgeQueryMsg>>builder()
                .settings(kafkaSettings)
                .topic(topicService.buildTopicName(topic))
                .readFromBeginning(readFullAndStop)
                .stopWhenRead(readFullAndStop)
                .clientId(clientId)
                .groupId(topicService.buildTopicName(group))
                .decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToEdgeQueryMsg.parseFrom(msg.getData()), msg.getHeaders()))
                .admin(admin)
                .statsService(consumerStatsService)
                .build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryStateProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<ToEdgeQueryMsg>>builder()
                .clientId("edgeQuery-state-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(edgeQueryConfig.getStateTopic()))
                .settings(kafkaSettings)
                .admin(edgeQueryStateAdmin)
                .build();
    }

    @Override
    public PartitionedQueueResponseTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> createEdgeQueryResponseTemplate(ScQueueHandler<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> handler) {
        var responseProducer = ScKafkaProducerTemplate.<ScProtoQueueMsg<FromEdgeQueryMsg>>builder()
                .settings(kafkaSettings)
                .clientId("edgeQuery-response-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(edgeQueryConfig.getResponsesTopic()))
                .admin(edgeQueryRequestsAdmin)
                .build();
        return PartitionedQueueResponseTemplate.<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>>builder()
                .key("edgeQuery")
                .handler(handler)
                .requestsTopic(topicService.buildTopicName(edgeQueryConfig.getRequestsTopic()))
                .consumerCreator(tpi -> createEdgeQueryMsgConsumer(edgeQueryConfig.getRequestsTopic(),
                        "edgeQuery-requests-consumer-" + serviceInfoProvider.getServiceId() + "-" + tpi.getPartition().orElse(999),
                        "edgeQuery-requests-consumer-group",
                        false, edgeQueryRequestsAdmin))
                .responseProducer(responseProducer)
                .pollInterval(edgeQueryConfig.getPollInterval())
                .requestTimeout(edgeQueryConfig.getMaxRequestTimeout())
                .maxPendingRequests(edgeQueryConfig.getMaxPendingRequests())
                .consumerExecutor(edgeQueryExecutors.getConsumersExecutor())
                .callbackExecutor(edgeQueryExecutors.getRequestExecutor())
                .consumerTaskExecutor(edgeQueryExecutors.getConsumerTaskExecutor())
                .stats(statsFactory.createMessagesStats(StatsType.EDGEQUERY.getName()))
                .build();
    }

    @Override
    public ScKafkaAdmin getEdgeQueryQueueAdmin() {
        return edgeQueryEventsAdmin;
    }

}
