// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.edgequery.processor;

import com.google.common.collect.Sets;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.ListeningExecutorService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.ExceptionUtil;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.EdgeQueryEvent;
import com.sconnect.server.common.data.edgequery.EdgeQueryEventType;
import com.sconnect.server.common.data.edgequery.EdgeQueryObject;
import com.sconnect.server.common.data.edgequery.EdgeQueryObjectKey;
import com.sconnect.server.common.data.edgequery.query.EdgeQueryRequest;
import com.sconnect.server.common.data.edgequery.query.EdgeQueryResponse;
import com.sconnect.server.common.data.edgequery.query.QueryResult;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.util.CollectionsUtil;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.edgequery.repo.EdgeQueryRepository;
import com.sconnect.server.edgequery.state.EdgeQueryPartitionService;
import com.sconnect.server.edgequery.state.EdgeQueryStateService;
import com.sconnect.server.edgequery.util.EdgeQueryMapper;
import com.sconnect.server.edgequery.util.VersionsStore;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.EdgeQueryEventMsg;
import com.sconnect.server.gen.transport.TransportProtos.FromEdgeQueryMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.ScQueueHandler;
import com.sconnect.server.queue.common.PartitionedQueueResponseTemplate;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.PartitionedQueueConsumerManager;
import com.sconnect.server.queue.discovery.DiscoveryService;
import com.sconnect.server.queue.discovery.QueueKey;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;
import com.sconnect.server.queue.edgequery.EdgeQueryComponent;
import com.sconnect.server.queue.edgequery.EdgeQueryConfig;
import com.sconnect.server.queue.edgequery.EdgeQueryConfig.EdgeQueryPartitioningStrategy;
import com.sconnect.server.queue.edgequery.EdgeQueryExecutors;
import com.sconnect.server.queue.edgequery.EdgeQueryQueueFactory;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static com.sconnect.server.common.msg.queue.TopicPartitionInfo.withTopic;

@EdgeQueryComponent
@Service
@RequiredArgsConstructor
@Slf4j
public class EdgeQueryProcessor implements ScQueueHandler<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> {

    private final EdgeQueryQueueFactory queueFactory;
    private final EdgeQueryMapper mapper;
    private final EdgeQueryRepository repository;
    private final EdgeQueryConfig config;
    private final EdgeQueryExecutors edgeQueryExecutors;
    private final EdgeQueryPartitionService partitionService;
    private final DiscoveryService discoveryService;
    private final TopicService topicService;
    private final ConfigurableApplicationContext applicationContext;
    private final EdgeQueryStateService stateService;

    private PartitionedQueueConsumerManager<ScProtoQueueMsg<ToEdgeQueryMsg>> eventConsumer;
    private PartitionedQueueResponseTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> responseTemplate;
    private ListeningExecutorService requestExecutor;
    private VersionsStore versionsStore;
    private final AtomicInteger counter = new AtomicInteger();

    @Getter
    private Consumer<Throwable> errorHandler;

    @PostConstruct
    private void init() {
        errorHandler = error -> {
            if (error instanceof OutOfMemoryError) {
                log.error("OOM detected, shutting down");
                repository.clear();
                discoveryService.setReady(false);
                Executors.newSingleThreadExecutor(SconnectThreadFactory.forName("edgeQuery-shutdown"))
                        .execute(applicationContext::close);
            }
        };
        requestExecutor = edgeQueryExecutors.getRequestExecutor();
        versionsStore = new VersionsStore(config.getVersionsCacheTtl());

        eventConsumer = PartitionedQueueConsumerManager.<ScProtoQueueMsg<ToEdgeQueryMsg>>create()
                .queueKey(new QueueKey(ServiceType.EDGEQUERY, config.getEventsTopic()))
                .topic(topicService.buildTopicName(config.getEventsTopic()))
                .pollInterval(config.getPollInterval())
                .msgPackProcessor((msgs, consumer, consumerKey, config) -> {
                    for (ScProtoQueueMsg<ToEdgeQueryMsg> queueMsg : msgs) {
                        if (consumer.isStopped()) {
                            return;
                        }
                        try {
                            ToEdgeQueryMsg msg = queueMsg.getValue();
                            process(msg, true);
                        } catch (Exception t) {
                            log.error("Failed to process message: {}", queueMsg, t);
                        }
                    }
                    consumer.commit();
                })
                .consumerCreator((config, tpi) -> queueFactory.createEdgeQueryEventsConsumer())
                .queueAdmin(queueFactory.getEdgeQueryQueueAdmin())
                .consumerExecutor(edgeQueryExecutors.getConsumersExecutor())
                .taskExecutor(edgeQueryExecutors.getConsumerTaskExecutor())
                .scheduler(edgeQueryExecutors.getScheduler())
                .uncaughtErrorHandler(errorHandler)
                .build();
        responseTemplate = queueFactory.createEdgeQueryResponseTemplate(this);

        stateService.init(eventConsumer, List.of(responseTemplate.getRequestConsumer()));
    }

    @EventListener
    public void onPartitionsChange(PartitionChangeEvent event) {
        if (event.getServiceType() != ServiceType.EDGEQUERY) {
            return;
        }
        try {
            Set<TopicPartitionInfo> newPartitions = event.getNewPartitions().get(new QueueKey(ServiceType.EDGEQUERY));
            stateService.process(withTopic(newPartitions, topicService.buildTopicName(config.getStateTopic())));
            // partitions for event and request consumers are updated by stateService

            Set<TopicPartitionInfo> oldPartitions = event.getOldPartitions().get(new QueueKey(ServiceType.EDGEQUERY));
            if (CollectionsUtil.isNotEmpty(oldPartitions)) {
                Set<Integer> removedPartitions = Sets.difference(oldPartitions, newPartitions).stream()
                        .map(tpi -> tpi.getPartition().orElse(-1)).collect(Collectors.toSet());
                if (removedPartitions.isEmpty()) {
                    return;
                }

                if (config.getPartitioningStrategy() == EdgeQueryPartitioningStrategy.TENANT) {
                    repository.clearIf(tenantId -> {
                        Integer partition = partitionService.resolvePartition(tenantId, null);
                        return removedPartitions.contains(partition);
                    });
                } else {
                    log.warn("Partitions {} were removed but shouldn't be (due to NONE partitioning strategy)", removedPartitions);
                }
            }
        } catch (Throwable t) {
            log.error("Failed to handle partition change event {}", event, t);
        }
    }

    @Override
    public ListenableFuture<ScProtoQueueMsg<FromEdgeQueryMsg>> handle(ScProtoQueueMsg<ToEdgeQueryMsg> queueMsg) {
        ToEdgeQueryMsg toEdgeQueryMsg = queueMsg.getValue();
        return requestExecutor.submit(() -> {
            EdgeQueryRequest request;
            TenantId tenantId;
            CustomerId customerId;
            try {
                request = Objects.requireNonNull(JacksonUtil.fromString(toEdgeQueryMsg.getRequestMsg().getValue(), EdgeQueryRequest.class));
                tenantId = getTenantId(toEdgeQueryMsg);
                customerId = getCustomerId(toEdgeQueryMsg);
            } catch (Exception e) {
                log.error("Failed to parse request msg: {}", toEdgeQueryMsg, e);
                throw e;
            }

            EdgeQueryResponse response = processRequest(tenantId, customerId, request);
            return new ScProtoQueueMsg<>(queueMsg.getKey(), FromEdgeQueryMsg.newBuilder()
                    .setResponseMsg(TransportProtos.EdgeQueryResponseMsg.newBuilder()
                            .setValue(JacksonUtil.toString(response))
                            .build())
                    .build(), queueMsg.getHeaders());
        });
    }

    @Override
    public ScProtoQueueMsg<FromEdgeQueryMsg> constructErrorResponseMsg(ScProtoQueueMsg<ToEdgeQueryMsg> request, Throwable e) {
        EdgeQueryResponse response = new EdgeQueryResponse();
        String errorMessage;
        if (e instanceof org.apache.kafka.common.errors.RecordTooLargeException) {
            errorMessage = "Result set is too large";
        } else if (e instanceof IllegalArgumentException || e instanceof NullPointerException) {
            errorMessage = "Invalid request format or missing data: " + ExceptionUtil.getMessage(e);
        } else {
            errorMessage = ExceptionUtil.getMessage(e);
        }
        response.setError(errorMessage);
        return new ScProtoQueueMsg<>(request.getKey(), FromEdgeQueryMsg.newBuilder()
                .setResponseMsg(TransportProtos.EdgeQueryResponseMsg.newBuilder()
                        .setValue(JacksonUtil.toString(response))
                        .build())
                .build(), request.getHeaders());
    }

    private EdgeQueryResponse processRequest(TenantId tenantId, CustomerId customerId, EdgeQueryRequest request) {
        EdgeQueryResponse response = new EdgeQueryResponse();
        try {
            if (request.getEntityDataQuery() != null) {
                PageData<QueryResult> result = repository.findEntityDataByQuery(tenantId, customerId,
                        request.getUserPermissions(), request.getEntityDataQuery(), false);
                response.setEntityDataQueryResult(result.mapData(QueryResult::toOldEntityData));
            } else if (request.getEntityCountQuery() != null) {
                long result = repository.countEntitiesByQuery(tenantId, customerId, request.getUserPermissions(), request.getEntityCountQuery(), tenantId.isSysTenantId());
                response.setEntityCountQueryResult(result);
            }
            log.trace("[{}] Request: {}, response: {}", tenantId, request, response);
        } catch (Throwable e) {
            log.error("[{}] Failed to process request: {}", tenantId, request, e);
            response.setError(ExceptionUtil.getMessage(e));
        }
        return response;
    }

    public void process(ToEdgeQueryMsg edgeQueryMsg, boolean backup) {
        log.trace("Processing message: {}", edgeQueryMsg);
        if (edgeQueryMsg.hasEventMsg()) {
            EdgeQueryEventMsg eventMsg = edgeQueryMsg.getEventMsg();
            TenantId tenantId = getTenantId(edgeQueryMsg);
            ObjectType objectType = ObjectType.valueOf(eventMsg.getObjectType());
            EdgeQueryEventType eventType = EdgeQueryEventType.valueOf(eventMsg.getEventType());
            Long version = eventMsg.hasVersion() ? eventMsg.getVersion() : null;
            EdgeQueryObject object = mapper.deserialize(objectType, eventMsg.getData().toByteArray(), false);

            if (version != null) {
                EdgeQueryObjectKey key = mapper.getKey(object);
                if (!versionsStore.isNew(key, version, eventType, eventMsg.getVersionsResetOnDelete())) {
                    return;
                }
            } else if (!ObjectType.unversionedTypes.contains(objectType)) {
                log.warn("[{}] {} doesn't have version: {}", tenantId, objectType, object);
            }
            if (backup) {
                stateService.save(tenantId, objectType, object.stringKey(), eventType, edgeQueryMsg);
            }

            int count = counter.incrementAndGet();
            if (count % 100000 == 0) {
                log.info("Processed {} events", count);
            }

            EdgeQueryEvent event = EdgeQueryEvent.builder()
                    .tenantId(tenantId)
                    .objectType(objectType)
                    .eventType(eventType)
                    .object(object)
                    .build();
            log.debug("Processing event: {}", event);
            repository.processEvent(event);
        }
    }

    private TenantId getTenantId(ToEdgeQueryMsg edgeQueryMsg) {
        return TenantId.fromUUID(new UUID(edgeQueryMsg.getTenantIdMSB(), edgeQueryMsg.getTenantIdLSB()));
    }

    private CustomerId getCustomerId(ToEdgeQueryMsg edgeQueryMsg) {
        if (edgeQueryMsg.getCustomerIdMSB() != 0 && edgeQueryMsg.getCustomerIdLSB() != 0) {
            return new CustomerId(new UUID(edgeQueryMsg.getCustomerIdMSB(), edgeQueryMsg.getCustomerIdLSB()));
        } else {
            return null;
        }
    }

    @PreDestroy
    public void destroy() throws InterruptedException {
        eventConsumer.stop();
        eventConsumer.awaitStop();
        responseTemplate.stop();
        stateService.stop();
        versionsStore.shutdown();
    }

}
