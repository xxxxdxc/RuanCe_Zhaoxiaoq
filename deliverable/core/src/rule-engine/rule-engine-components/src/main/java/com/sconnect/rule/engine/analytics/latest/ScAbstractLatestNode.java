// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.msg.queue.PartitionChangeMsg;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.sconnect.common.util.DonAsynchron.withCallback;
import static com.sconnect.server.common.data.DataConstants.QUEUE_NAME;
import static com.sconnect.server.common.data.msg.ScNodeConnectionType.SUCCESS;

public abstract class ScAbstractLatestNode<C extends ScAbstractLatestNodeConfiguration> implements ScNode {

    private final Gson gson = new Gson();

    protected C config;
    private long delay;
    private long lastScheduledTs;
    private UUID nextTickId;
    protected String queueName;
    protected String outMsgType;

    private EntityId parentEntitiesQueryRoot;
    private ParentEntitiesQuery parentEntitiesQuery;

    private final AtomicBoolean initialized = new AtomicBoolean(false);

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        config = loadMapperNodeConfig(configuration);
        parentEntitiesQuery = config.getParentEntitiesQuery();
        queueName = ctx.getQueueName();
        delay = config.getPeriodTimeUnit().toMillis(config.getPeriodValue());
        outMsgType = StringUtils.notBlankOrDefault(config.getOutMsgType(), ScMsgType.POST_TELEMETRY_REQUEST.name());

        parentEntitiesQueryRoot = getParentEntitiesQueryRoot(config.getParentEntitiesQuery());
        ctx.checkTenantEntity(parentEntitiesQueryRoot);

        initializeIfLocalEntity(ctx, parentEntitiesQueryRoot);
    }

    private static EntityId getParentEntitiesQueryRoot(ParentEntitiesQuery query) throws ScNodeException {
        EntityId parentEntitiesQueryRoot;
        if (query instanceof ParentEntitiesSingleEntity singleEntity) {
            parentEntitiesQueryRoot = singleEntity.getEntityId();
        } else if (query instanceof ParentEntitiesGroup entitiesGroup) {
            parentEntitiesQueryRoot = entitiesGroup.getEntityGroupId();
        } else if (query instanceof ParentEntitiesRelationsQuery relationsQuery) {
            parentEntitiesQueryRoot = relationsQuery.getRootEntityId();
        } else {
            throw new ScNodeException("Unknown parent entity query type: " + query.getClass().getSimpleName(), true);
        }
        return parentEntitiesQueryRoot;
    }

    private void initializeIfLocalEntity(ScContext ctx, EntityId entityId) {
        if (ctx.isLocalEntity(entityId)) {
            if (initialized.compareAndSet(false, true)) {
                scheduleTickMsg(ctx);
            }
        } else if (initialized.compareAndSet(true, false)) {
            destroy();
        }
    }

    @Override
    public void onPartitionChangeMsg(ScContext ctx, PartitionChangeMsg msg) {
        initializeIfLocalEntity(ctx, parentEntitiesQueryRoot);
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        if (initialized.get() && msg.isTypeOf(tickMessageType()) && msg.getId().equals(nextTickId)) {
            withCallback(aggregate(ctx),
                    success -> {
                        if (initialized.get()) {
                            scheduleTickMsg(ctx);
                        }
                    },
                    error -> {
                        if (initialized.get()) {
                            ctx.tellFailure(msg, error);
                            scheduleTickMsg(ctx);
                        }
                    });
        }
    }

    private void scheduleTickMsg(ScContext ctx) {
        long curTs = System.currentTimeMillis();
        if (lastScheduledTs == 0L) {
            lastScheduledTs = curTs;
        }
        lastScheduledTs = lastScheduledTs + delay;
        long curDelay = Math.max(0L, (lastScheduledTs - curTs));
        ScMsg tickMsg = ctx.newMsg(queueName, tickMessageType(), ctx.getSelfId(), ScMsgMetaData.EMPTY, ScMsg.EMPTY_STRING);
        nextTickId = tickMsg.getId();
        ctx.tellSelf(tickMsg, curDelay);
    }

    private ListenableFuture<List<ScMsg>> aggregate(ScContext ctx) {
        ListenableFuture<List<EntityId>> parentEntityIdsFuture = parentEntitiesQuery.getParentEntitiesAsync(ctx);
        return Futures.transformAsync(parentEntityIdsFuture, parentEntityIds -> {
            List<ListenableFuture<ScMsg>> msgFutures = new ArrayList<>();
            String dataTs = Long.toString(System.currentTimeMillis());
            parentEntityIds.forEach(parentEntityId -> {
                Map<EntityId, List<ListenableFuture<Optional<JsonObject>>>> aggregateFuturesMap = doParentAggregations(ctx, parentEntityId);
                aggregateFuturesMap.forEach((originatorId, aggregateFutures) -> aggregateFutures.forEach(aggregateFuture -> {
                    ListenableFuture<Optional<JsonObject>>
                            aggregateFutureWithFallback = Futures.catching(aggregateFuture, Throwable.class, e -> {
                        ScMsg msg = ScMsg.newMsg()
                                .queueName(queueName)
                                .type(outMsgType)
                                .originator(originatorId)
                                .copyMetaData(ScMsgMetaData.EMPTY)
                                .data(ScMsg.EMPTY_STRING)
                                .build();
                        ctx.enqueueForTellFailure(msg, e.getMessage());
                        return Optional.empty();
                    }, MoreExecutors.directExecutor());
                    ListenableFuture<ScMsg> msgFuture = Futures.transform(aggregateFutureWithFallback, element -> {
                        if (element.isPresent()) {
                            ScMsgMetaData metaData = new ScMsgMetaData();
                            metaData.putValue("ts", dataTs);
                            JsonObject messageData = element.get();
                            ScMsg msg = ScMsg.newMsg()
                                    .queueName(queueName)
                                    .type(outMsgType)
                                    .originator(originatorId)
                                    .copyMetaData(metaData)
                                    .data(gson.toJson(messageData))
                                    .build();
                            ctx.enqueueForTellNext(msg, SUCCESS);
                            return msg;
                        } else {
                            return null;
                        }
                    }, MoreExecutors.directExecutor());
                    msgFutures.add(msgFuture);
                }));
            });
            return Futures.allAsList(msgFutures);
        }, ctx.getDbCallbackExecutor());
    }

    protected abstract C loadMapperNodeConfig(ScNodeConfiguration configuration) throws ScNodeException;

    protected abstract ScMsgType tickMessageType();

    protected abstract Map<EntityId, List<ListenableFuture<Optional<JsonObject>>>> doParentAggregations(ScContext ctx, EntityId parentEntityId);

    @Override
    public void destroy() {
        initialized.set(false);
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        boolean hasChanges = false;
        switch (fromVersion) {
            case 0:
                if (!oldConfiguration.hasNonNull("outMsgType")) {
                    ((ObjectNode) oldConfiguration).put("outMsgType", ScMsgType.POST_TELEMETRY_REQUEST.name());
                    hasChanges = true;
                }
            case 1:
                if (oldConfiguration.has(QUEUE_NAME)) {
                    hasChanges = true;
                    ((ObjectNode) oldConfiguration).remove(QUEUE_NAME);
                }
                break;
        }
        return new ScPair<>(hasChanges, oldConfiguration);
    }

}
