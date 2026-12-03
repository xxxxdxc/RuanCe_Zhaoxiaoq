// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf.ctx.state;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.gen.transport.TransportProtos.CalculatedFieldStateProto;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgHeaders;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.PartitionedQueueConsumerManager;
import com.sconnect.server.queue.common.state.KafkaQueueStateService;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.QueueKey;
import com.sconnect.server.queue.kafka.ScKafkaProducerTemplate;
import com.sconnect.server.queue.provider.ScRuleEngineQueueFactory;
import com.sconnect.server.service.cf.AbstractCalculatedFieldStateService;
import com.sconnect.server.service.cf.ctx.CalculatedFieldEntityCtxId;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static com.sconnect.server.queue.common.AbstractScQueueTemplate.bytesToString;
import static com.sconnect.server.queue.common.AbstractScQueueTemplate.bytesToUuid;
import static com.sconnect.server.queue.common.AbstractScQueueTemplate.stringToBytes;
import static com.sconnect.server.queue.common.AbstractScQueueTemplate.uuidToBytes;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnExpression("('${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' || '${service.type:null}'=='" + ScServiceTypes.RULE_ENGINE + "') && '${queue.type:null}'=='kafka'")
public class KafkaCalculatedFieldStateService extends AbstractCalculatedFieldStateService {

    private final ScRuleEngineQueueFactory queueFactory;
    private final PartitionService partitionService;

    @Value("${queue.calculated_fields.poll_interval:25}")
    private long pollInterval;
    @Value("${queue.calculated_fields.pack_processing_timeout:60000}")
    private long packProcessingTimeout;

    private ScKafkaProducerTemplate<ScProtoQueueMsg<CalculatedFieldStateProto>> stateProducer;

    private final AtomicInteger counter = new AtomicInteger();

    @Override
    public void init(PartitionedQueueConsumerManager<ScProtoQueueMsg<ToCalculatedFieldMsg>> eventConsumer) {
        var queueKey = new QueueKey(ServiceType.SC_RULE_ENGINE, DataConstants.CF_STATES_QUEUE_NAME);
        PartitionedQueueConsumerManager<ScProtoQueueMsg<CalculatedFieldStateProto>> stateConsumer = PartitionedQueueConsumerManager.<ScProtoQueueMsg<CalculatedFieldStateProto>>create()
                .queueKey(queueKey)
                .topic(partitionService.getTopic(queueKey))
                .pollInterval(pollInterval)
                .msgPackProcessor((msgs, consumer, consumerKey, config) -> {
                    CountDownLatch completionLatch = new CountDownLatch(msgs.size());
                    for (ScProtoQueueMsg<CalculatedFieldStateProto> msg : msgs) {
                        ScCallback callback = new ScCallback() {
                            @Override
                            public void onSuccess() {
                                int processedMsgCount = counter.incrementAndGet();
                                if (processedMsgCount % 10000 == 0) {
                                    log.info("Processed {} CF state messages", processedMsgCount);
                                }
                                completionLatch.countDown();
                            }

                            @Override
                            public void onFailure(Throwable t) {
                                log.error("Failed to process CF state message: {}", msg, t);
                                completionLatch.countDown();
                            }
                        };

                        try {
                            if (msg.getValue() != null) {
                                processRestoredState(msg.getValue(), consumerKey.partition(), callback);
                            } else {
                                processRestoredState(getStateId(msg.getHeaders()), null, consumerKey.partition(), callback);
                            }
                        } catch (Throwable t) {
                            callback.onFailure(t);
                        }
                    }

                    boolean success = completionLatch.await(packProcessingTimeout, TimeUnit.MILLISECONDS);
                    if (!success) {
                        log.error("Timeout to process CF state messages pack of size {}", msgs.size());
                    }
                })
                .consumerCreator((queueConfig, tpi) -> queueFactory.createCalculatedFieldStateConsumer())
                .queueAdmin(queueFactory.getCalculatedFieldQueueAdmin())
                .consumerExecutor(eventConsumer.getConsumerExecutor())
                .scheduler(eventConsumer.getScheduler())
                .taskExecutor(eventConsumer.getTaskExecutor())
                .build();
        super.stateService = KafkaQueueStateService.<ScProtoQueueMsg<ToCalculatedFieldMsg>, ScProtoQueueMsg<CalculatedFieldStateProto>>builder()
                .eventConsumer(eventConsumer)
                .stateConsumer(stateConsumer)
                .build();
        this.stateProducer = (ScKafkaProducerTemplate<ScProtoQueueMsg<CalculatedFieldStateProto>>) queueFactory.createCalculatedFieldStateProducer();
    }

    @Override
    protected void doPersist(CalculatedFieldEntityCtxId stateId, CalculatedFieldStateProto stateMsgProto, ScCallback callback) {
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_RULE_ENGINE, DataConstants.CF_STATES_QUEUE_NAME, stateId.tenantId(), stateId.entityId());
        ScProtoQueueMsg<CalculatedFieldStateProto> msg = new ScProtoQueueMsg<>(stateId.entityId().getId(), stateMsgProto);
        if (stateMsgProto == null) {
            putStateId(msg.getHeaders(), stateId);
        }
        stateProducer.send(tpi, stateId.toKey(), msg, new ScQueueCallback() {
            @Override
            public void onSuccess(ScQueueMsgMetadata metadata) {
            }

            @Override
            public void onFailure(Throwable t) {
                log.error("Failed to send state message: {}", stateId, t);
            }
        });
        callback.onSuccess();
    }

    @Override
    protected void doRemove(CalculatedFieldEntityCtxId stateId, ScCallback callback) {
        doPersist(stateId, null, callback);
    }

    private void putStateId(ScQueueMsgHeaders headers, CalculatedFieldEntityCtxId stateId) {
        headers.put("tenantId", uuidToBytes(stateId.tenantId().getId()));
        headers.put("cfId", uuidToBytes(stateId.cfId().getId()));
        headers.put("entityId", uuidToBytes(stateId.entityId().getId()));
        headers.put("entityType", stringToBytes(stateId.entityId().getEntityType().name()));
    }

    private CalculatedFieldEntityCtxId getStateId(ScQueueMsgHeaders headers) {
        TenantId tenantId = TenantId.fromUUID(bytesToUuid(headers.get("tenantId")));
        CalculatedFieldId cfId = new CalculatedFieldId(bytesToUuid(headers.get("cfId")));
        EntityId entityId = EntityIdFactory.getByTypeAndUuid(bytesToString(headers.get("entityType")), bytesToUuid(headers.get("entityId")));
        return new CalculatedFieldEntityCtxId(tenantId, cfId, entityId);
    }

    @Override
    public void stop() {
        super.stop();
        stateProducer.stop();
    }

}
