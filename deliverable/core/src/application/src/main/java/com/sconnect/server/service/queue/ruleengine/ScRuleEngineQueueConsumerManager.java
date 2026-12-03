// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue.ruleengine;

import com.google.protobuf.ProtocolStringList;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.queue.Queue;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.gen.MsgProtos;
import com.sconnect.server.common.msg.queue.QueueToRuleEngineMsg;
import com.sconnect.server.common.msg.queue.RuleEngineException;
import com.sconnect.server.common.msg.queue.RuleNodeInfo;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScMsgCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.MainQueueConsumerManager;
import com.sconnect.server.queue.common.consumer.ScQueueConsumerManagerTask;
import com.sconnect.server.queue.common.consumer.ScQueueConsumerManagerTask.DeleteQueueTask;
import com.sconnect.server.queue.common.consumer.ScQueueConsumerTask;
import com.sconnect.server.queue.common.consumer.ScQueueConsumerTask.ConsumerKey;
import com.sconnect.server.queue.discovery.QueueKey;
import com.sconnect.server.service.queue.ScMsgPackCallback;
import com.sconnect.server.service.queue.ScMsgPackProcessingContext;
import com.sconnect.server.service.queue.ScMsgPackProcessingContextFactory;
import com.sconnect.server.service.queue.ScRuleEngineConsumerStats;
import com.sconnect.server.service.queue.processing.ScRuleEngineProcessingDecision;
import com.sconnect.server.service.queue.processing.ScRuleEngineProcessingResult;
import com.sconnect.server.service.queue.processing.ScRuleEngineProcessingStrategy;
import com.sconnect.server.service.queue.processing.ScRuleEngineSubmitStrategy;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
public class ScRuleEngineQueueConsumerManager extends MainQueueConsumerManager<ScProtoQueueMsg<ToRuleEngineMsg>, Queue> {

    public static final String SUCCESSFUL_STATUS = "successful";
    public static final String FAILED_STATUS = "failed";

    private final ScRuleEngineConsumerContext ctx;
    private final ScRuleEngineConsumerStats stats;
    private final ScMsgPackProcessingContextFactory packProcessingContextFactory;

    @Builder(builderMethodName = "create") // not to conflict with super.builder()
    public ScRuleEngineQueueConsumerManager(ScRuleEngineConsumerContext ctx,
                                            QueueKey queueKey,
                                            ExecutorService consumerExecutor,
                                            ScheduledExecutorService scheduler,
                                            ExecutorService taskExecutor,
                                            ScMsgPackProcessingContextFactory packProcessingContextFactory) {
        super(queueKey, null, null,
                (queueConfig, tpi) -> {
                    Integer partitionId = tpi != null ? tpi.getPartition().orElse(-1) : null;
                    return ctx.getQueueFactory().createToRuleEngineMsgConsumer(queueConfig, partitionId);
                },
                consumerExecutor, scheduler, taskExecutor, null);
        this.ctx = ctx;
        this.stats = new ScRuleEngineConsumerStats(queueKey, ctx.getStatsFactory());
        this.packProcessingContextFactory = packProcessingContextFactory;
    }

    public void delete(boolean drainQueue) {
        addTask(new DeleteQueueTask(drainQueue));
    }

    @Override
    protected void processTask(ScQueueConsumerManagerTask task) {
        if (task instanceof DeleteQueueTask deleteQueueTask) {
            doDelete(deleteQueueTask.drainQueue());
        }
    }

    private void doDelete(boolean drainQueue) {
        stopped = true;
        log.info("[{}] Handling queue deletion", queueKey);
        consumerWrapper.getConsumers().forEach(ScQueueConsumerTask::awaitCompletion);

        List<ScQueueConsumer<ScProtoQueueMsg<ToRuleEngineMsg>>> queueConsumers = consumerWrapper.getConsumers().stream()
                .map(ScQueueConsumerTask::getConsumer).collect(Collectors.toList());
        consumerExecutor.submit(() -> {
            if (drainQueue) {
                drainQueue(queueConsumers);
            }

            queueConsumers.forEach(consumer -> {
                for (String topic : consumer.getFullTopicNames()) {
                    try {
                        ctx.getQueueAdmin().deleteTopic(topic);
                        log.info("Deleted topic {}", topic);
                    } catch (Exception e) {
                        log.error("Failed to delete topic {}", topic, e);
                    }
                }
                try {
                    consumer.unsubscribe();
                } catch (Exception e) {
                    log.error("[{}] Failed to unsubscribe consumer", queueKey, e);
                }
            });
        });
    }

    @Override
    protected void processMsgs(List<ScProtoQueueMsg<ToRuleEngineMsg>> msgs,
                               ScQueueConsumer<ScProtoQueueMsg<ToRuleEngineMsg>> consumer,
                               ConsumerKey consumerKey,
                               Queue queue) throws Exception {
        ScRuleEngineSubmitStrategy submitStrategy = getSubmitStrategy(queue);
        ScRuleEngineProcessingStrategy ackStrategy = getProcessingStrategy(queue);
        submitStrategy.init(msgs);
        while (!stopped && !consumer.isStopped()) {
            ScMsgPackProcessingContext packCtx = packProcessingContextFactory.create(queue.getName(), submitStrategy, ackStrategy.isSkipTimeoutMsgs());
            submitStrategy.submitAttempt((id, msg) -> submitMessage(packCtx, id, msg));

            final boolean timeout = !packCtx.await(queue.getPackProcessingTimeout(), TimeUnit.MILLISECONDS);

            ScRuleEngineProcessingResult result = new ScRuleEngineProcessingResult(queue.getName(), timeout, packCtx);
            if (timeout) {
                printFirstOrAll(packCtx, packCtx.getPendingMap(), "Timeout");
            }
            if (!packCtx.getFailedMap().isEmpty()) {
                printFirstOrAll(packCtx, packCtx.getFailedMap(), "Failed");
            }
            packCtx.printProfilerStats();

            ScRuleEngineProcessingDecision decision = ackStrategy.analyze(result);
            if (ctx.isStatsEnabled()) {
                stats.log(result, decision.isCommit());
            }

            packCtx.cleanup();

            if (decision.isCommit()) {
                submitStrategy.stop();
                consumer.commit();
                break;
            } else {
                submitStrategy.update(decision.getReprocessMap());
            }
        }
    }

    private ScRuleEngineSubmitStrategy getSubmitStrategy(Queue queue) {
        return ctx.getSubmitStrategyFactory().newInstance(queue.getName(), queue.getSubmitStrategy());
    }

    private ScRuleEngineProcessingStrategy getProcessingStrategy(Queue queue) {
        return ctx.getProcessingStrategyFactory().newInstance(queue.getName(), queue.getProcessingStrategy());
    }

    private void submitMessage(ScMsgPackProcessingContext packCtx, UUID id, ScProtoQueueMsg<ToRuleEngineMsg> msg) {
        log.trace("[{}] Creating callback for topic {} message: {}", id, config.getName(), msg.getValue());
        ToRuleEngineMsg toRuleEngineMsg = msg.getValue();
        TenantId tenantId = TenantId.fromUUID(new UUID(toRuleEngineMsg.getTenantIdMSB(), toRuleEngineMsg.getTenantIdLSB()));
        ScMsgCallback callback = ctx.isPrometheusStatsEnabled() ?
                new ScMsgPackCallback(id, tenantId, packCtx, stats.getTimer(tenantId, SUCCESSFUL_STATUS), stats.getTimer(tenantId, FAILED_STATUS)) :
                new ScMsgPackCallback(id, tenantId, packCtx);
        try {
            if (!toRuleEngineMsg.getScMsg().isEmpty() || toRuleEngineMsg.hasScMsgProto()) {
                forwardToRuleEngineActor(config.getName(), tenantId, toRuleEngineMsg, callback);
            } else {
                callback.onSuccess();
            }
        } catch (Exception e) {
            callback.onFailure(new RuleEngineException(e.getMessage(), e));
        }
    }

    private void forwardToRuleEngineActor(String queueName, TenantId tenantId, ToRuleEngineMsg toRuleEngineMsg, ScMsgCallback callback) {
        ScMsg scMsg = ProtoUtils.fromScMsgProto(queueName, toRuleEngineMsg, callback);
        QueueToRuleEngineMsg msg;
        ProtocolStringList relationTypesList = toRuleEngineMsg.getRelationTypesList();
        Set<String> relationTypes;
        if (relationTypesList.size() == 1) {
            relationTypes = Collections.singleton(relationTypesList.get(0));
        } else {
            relationTypes = new HashSet<>(relationTypesList);
        }
        msg = new QueueToRuleEngineMsg(tenantId, scMsg, relationTypes, toRuleEngineMsg.getFailureMessage());
        ctx.getActorContext().tell(msg);
    }

    private void printFirstOrAll(ScMsgPackProcessingContext ctx, Map<UUID, ScProtoQueueMsg<ToRuleEngineMsg>> map, String prefix) {
        boolean printAll = log.isTraceEnabled();
        log.info("[{}] {} to process [{}] messages", queueKey, prefix, map.size());
        for (Map.Entry<UUID, ScProtoQueueMsg<ToRuleEngineMsg>> pending : map.entrySet()) {
            ToRuleEngineMsg tmp = pending.getValue().getValue();
            ScMsg tmpMsg = ProtoUtils.fromScMsgProto(config.getName(), tmp, ScMsgCallback.EMPTY);
            RuleNodeInfo ruleNodeInfo = ctx.getLastVisitedRuleNode(pending.getKey());
            if (printAll) {
                log.trace("[{}][{}] {} to process message: {}, Last Rule Node: {}", queueKey, TenantId.fromUUID(new UUID(tmp.getTenantIdMSB(), tmp.getTenantIdLSB())), prefix, tmpMsg, ruleNodeInfo);
            } else {
                log.info("[{}] {} to process message: {}, Last Rule Node: {}", TenantId.fromUUID(new UUID(tmp.getTenantIdMSB(), tmp.getTenantIdLSB())), prefix, tmpMsg, ruleNodeInfo);
                break;
            }
        }
    }

    public void printStats(long ts) {
        stats.printStats();
        ctx.getStatisticsService().reportQueueStats(ts, stats);
        stats.reset();
    }

    private void drainQueue(List<ScQueueConsumer<ScProtoQueueMsg<ToRuleEngineMsg>>> consumers) {
        long finishTs = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(ctx.getTopicDeletionDelayInSec());
        try {
            int n = 0;
            while (System.currentTimeMillis() <= finishTs) {
                for (ScQueueConsumer<ScProtoQueueMsg<ToRuleEngineMsg>> consumer : consumers) {
                    List<ScProtoQueueMsg<ToRuleEngineMsg>> msgs = consumer.poll(config.getPollInterval());
                    if (msgs.isEmpty()) {
                        continue;
                    }
                    for (ScProtoQueueMsg<ToRuleEngineMsg> msg : msgs) {
                        try {
                            MsgProtos.ScMsgProto scMsgProto = ProtoUtils.getScMsgProto(msg.getValue());
                            EntityId originator = EntityIdFactory.getByTypeAndUuid(scMsgProto.getEntityType(), new UUID(scMsgProto.getEntityIdMSB(), scMsgProto.getEntityIdLSB()));

                            TopicPartitionInfo tpi = ctx.getPartitionService().resolve(ServiceType.SC_RULE_ENGINE, config.getName(), TenantId.SYS_TENANT_ID, originator);
                            ctx.getProducerProvider().getRuleEngineMsgProducer().send(tpi, msg, null);
                            n++;
                        } catch (Throwable e) {
                            log.warn("Failed to move message to system {}: {}", consumer.getTopic(), msg, e);
                        }
                    }
                    consumer.commit();
                }
            }
            if (n > 0) {
                log.info("Moved {} messages from {} to system {}", n, queueKey, config.getName());
            }
        } catch (Exception e) {
            log.error("[{}] Failed to drain queue", queueKey, e);
        }
    }

}
