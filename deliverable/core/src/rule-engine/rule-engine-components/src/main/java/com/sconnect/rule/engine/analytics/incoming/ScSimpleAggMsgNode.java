// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.incoming;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.util.Pair;
import com.sconnect.common.util.DonAsynchron;
import com.sconnect.rule.engine.analytics.incoming.state.StatePersistPolicy;
import com.sconnect.rule.engine.analytics.incoming.state.ScIntervalState;
import com.sconnect.rule.engine.analytics.latest.ParentEntitiesQuery;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.msg.queue.PartitionChangeMsg;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static com.sconnect.server.common.data.DataConstants.QUEUE_NAME;

@Slf4j
@RuleNode(
        type = ComponentType.ANALYTICS,
        name = "aggregate stream",
        configClazz = ScSimpleAggMsgNodeConfiguration.class,
        version = 2,
        hasQueueName = true,
        nodeDescription = "Aggregates incoming data stream grouped by originator Entity Id",
        nodeDetails = "Calculates MIN/MAX/SUM/AVG/COUNT/UNIQUE based on the incoming data stream. " +
                "Groups incoming data stream based on originator id of the message (i.e. particular device, asset, customer) and <b>\"aggregation interval value\"</b> into Intervals.<br/><br/>" +
                "Intervals are periodically persisted based on <b>\"interval persistence policy\"</b> and <b>\"interval check value\"</b>.<br/><br/>" +
                "Intervals are cached in memory based on <b>\"Interval TTL value\"</b>.<br/><br/>" +
                "State of the Intervals are persisted as timeseries entities based on <b>\"state persistence policy\"</b> and <b>\"state persistence value\"</b>.<br/><br/>" +
                "In case there is no data for certain entity, it might be useful to generate default values for those entities. " +
                "To lookup those entities one may select <b>\"Create intervals automatically\"</b> checkbox and configure <b>\"Interval entities\"</b>.<br/><br/>" +
                "Generates outgoing messages with the results of the aggregation for particular interval. By default, an outgoing message generates with 'POST_TELEMETRY_REQUEST' type. " +
                "The type of the outgoing messages controls under \"<b>Output message type</b>\" configuration parameter.",
        configDirective = "scAnalyticsNodeAggregateIncomingConfig",
        icon = "functions",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/analytics/aggregate-stream/"
)
public class ScSimpleAggMsgNode implements ScNode {

    private final Gson gson = new Gson();

    private StatePersistPolicy statePersistPolicy;
    private IntervalPersistPolicy intervalPersistPolicy;
    private ScSimpleAggMsgNodeConfiguration config;
    private ScIntervalTable intervals;
    private UUID nextReportTickId;
    private UUID nextPersistTickId;
    private UUID nextEntitiesTickId;
    private long intervalReportCheckPeriod;
    private long statePersistCheckPeriod;
    private long entitiesCheckPeriod;
    private String queueName;
    private String outMsgType;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        this.config = ScNodeUtils.convert(configuration, ScSimpleAggMsgNodeConfiguration.class);
        this.queueName = ctx.getQueueName();
        this.statePersistPolicy = StatePersistPolicy.valueOf(config.getStatePersistencePolicy());
        this.intervalPersistPolicy = IntervalPersistPolicy.valueOf(config.getIntervalPersistencePolicy());
        this.intervals = new ScIntervalTable(ctx, config);
        this.intervalReportCheckPeriod = Math.max(TimeUnit.valueOf(config.getIntervalCheckTimeUnit()).toMillis(config.getIntervalCheckValue()), TimeUnit.MINUTES.toMillis(1));
        this.statePersistCheckPeriod = Math.max(TimeUnit.valueOf(config.getStatePersistenceTimeUnit()).toMillis(config.getStatePersistenceValue()), TimeUnit.MINUTES.toMillis(1));
        this.outMsgType = StringUtils.isNotBlank(config.getOutMsgType()) ? config.getOutMsgType() : ScMsgType.POST_TELEMETRY_REQUEST.name();
        scheduleReportTickMsg(ctx, null);
        if (StatePersistPolicy.PERIODICALLY.name().equalsIgnoreCase(config.getStatePersistencePolicy())) {
            scheduleStatePersistTickMsg(ctx, null);
        }
        if (config.isAutoCreateIntervals()) {
            this.entitiesCheckPeriod = Math.max(config.getPeriodTimeUnit().toMillis(config.getPeriodValue()), TimeUnit.MINUTES.toMillis(1));
            initEntities(ctx, null);
            scheduleEntitiesTickMsg(ctx, null);
        }
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) throws ExecutionException, InterruptedException {
        switch (msg.getInternalType()) {
            case SC_SIMPLE_AGG_REPORT_SELF_MSG:
                onIntervalTickMsg(ctx, msg);
                break;
            case SC_SIMPLE_AGG_PERSIST_SELF_MSG:
                onPersistTickMsg(ctx, msg);
                break;
            case SC_SIMPLE_AGG_ENTITIES_SELF_MSG:
                onEntitiesTickMsg(ctx, msg);
                break;
            default:
                onDataMsg(ctx, msg);
                break;
        }
    }

    @Override
    public void onPartitionChangeMsg(ScContext ctx, PartitionChangeMsg msg) {
        log.trace("Cluster change msg received: {}", msg);
        intervals.cleanupEntities(ctx);
    }

    private void onDataMsg(ScContext ctx, ScMsg msg) throws ExecutionException, InterruptedException {
        EntityId entityId = msg.getOriginator();
        long ts = extractTs(msg);
        JsonElement value = extractValue(msg);
        Pair<Long, ScIntervalState> statePair = intervals.getByEntityIdAndTs(entityId, ts);
        ScIntervalState state = statePair.getSecond();
        state.update(value);

        log.trace("Data Msg received: {}", msg);
        if (state.hasChangesToPersist() && statePersistPolicy == StatePersistPolicy.ON_EACH_CHANGE) {
            log.trace("Persisting state: {}", state);
            DonAsynchron.withCallback(intervals.saveIntervalState(entityId, ts, state),
                    v -> {
                        ctx.getPeContext().ack(msg);
                        state.clearChangesToPersist();
                        log.trace("Cleared state after persising: {}", state);
                    },
                    t -> ctx.tellFailure(msg, t),
                    ctx.getDbCallbackExecutor());
        } else {
            ctx.getPeContext().ack(msg);
        }

        if (state.hasChangesToReport() && intervalPersistPolicy == IntervalPersistPolicy.ON_EACH_MESSAGE) {
            reportInterval(ctx, entityId, statePair.getFirst(), state);
            state.clearChangesToReport();
        }
    }

    private void onIntervalTickMsg(ScContext ctx, ScMsg msg) {
        if (!msg.getId().equals(nextReportTickId)) {
            return;
        }
        scheduleReportTickMsg(ctx, msg);
        log.trace("Reporting intervals!");
        intervals.getStatesToReport(intervalPersistPolicy).forEach((entityId, entityStates) -> entityStates.forEach((ts, interval) -> {
            reportInterval(ctx, entityId, ts, interval);
        }));

        intervals.cleanupStatesUsingTTL();
    }

    private void reportInterval(ScContext ctx, EntityId entityId, Long ts, ScIntervalState interval) {
        log.trace("Reporting interval: [{}][{}]", ts, interval);
        ScMsgMetaData metaData = new ScMsgMetaData();
        metaData.putValue("ts", Long.toString(ts));
        metaData.putValue("overwriteValue", "true");
        ctx.enqueueForTellNext(ScMsg.newMsg()
                .queueName(queueName)
                .type(outMsgType)
                .originator(entityId)
                .copyMetaData(metaData)
                .data(interval.toValueJson(gson, config.getOutputValueKey()))
                .build(), ScNodeConnectionType.SUCCESS);
    }

    private void onPersistTickMsg(ScContext ctx, ScMsg msg) {
        if (!msg.getId().equals(nextPersistTickId)) {
            return;
        }
        scheduleStatePersistTickMsg(ctx, msg);
        log.trace("[{}] Persisting states!", ctx.getSelfId());
        intervals.getStatesToPersist().forEach((entityId, entityStates) -> entityStates.forEach((ts, state) -> {
            log.trace("[{}] Persisting state: [{}][{}]", ctx.getSelfId(), ts, state);
            intervals.saveIntervalState(entityId, ts, state);
        }));

        intervals.cleanupStatesUsingTTL();
    }

    private void onEntitiesTickMsg(ScContext ctx, ScMsg msg) {
        if (!msg.getId().equals(nextEntitiesTickId)) {
            return;
        }
        scheduleEntitiesTickMsg(ctx, msg);
        initEntities(ctx, msg);
    }

    private void initEntities(ScContext ctx, ScMsg msg) {
        log.trace("[{}] Lookup entities!", ctx.getSelfId());
        ParentEntitiesQuery query = config.getParentEntitiesQuery();
        if (query.useParentEntitiesOnlyForSimpleAggregation()) {
            addIntervals(ctx, msg, query.getLocalParentEntitiesAsync(ctx));
        } else {
            DonAsynchron.withCallback(query.getLocalParentEntitiesAsync(ctx), parents -> {
                for (EntityId parentId : parents) {
                    addIntervals(ctx, msg, query.getChildEntitiesAsync(ctx, parentId));
                }
            }, getErrorsConsumer(ctx, msg), ctx.getDbCallbackExecutor());
        }
    }

    private void addIntervals(ScContext ctx, ScMsg msg, ListenableFuture<List<EntityId>> entities) {
        DonAsynchron.withCallback(entities,
                tmp -> intervals.addEntities(ctx, msg, tmp), getErrorsConsumer(ctx, msg), ctx.getDbCallbackExecutor());
    }

    private Consumer<Throwable> getErrorsConsumer(ScContext ctx, ScMsg msg) {
        return t -> {
            if (msg != null) {
                ctx.tellFailure(msg, t);
            }
        };
    }

    void scheduleReportTickMsg(ScContext ctx, ScMsg msg) {
        ScMsg tickMsg = ctx.newMsg(queueName, ScMsgType.SC_SIMPLE_AGG_REPORT_SELF_MSG, ctx.getSelfId(),
                getCustomerId(msg), ScMsgMetaData.EMPTY, ScMsg.EMPTY_STRING);
        nextReportTickId = tickMsg.getId();
        ctx.tellSelf(tickMsg, intervalReportCheckPeriod);
    }

    private void scheduleStatePersistTickMsg(ScContext ctx, ScMsg msg) {
        ScMsg tickMsg = ctx.newMsg(queueName, ScMsgType.SC_SIMPLE_AGG_PERSIST_SELF_MSG, ctx.getSelfId(),
                getCustomerId(msg), ScMsgMetaData.EMPTY, ScMsg.EMPTY_STRING);
        nextPersistTickId = tickMsg.getId();
        ctx.tellSelf(tickMsg, statePersistCheckPeriod);
    }

    private void scheduleEntitiesTickMsg(ScContext ctx, ScMsg msg) {
        ScMsg tickMsg = ctx.newMsg(queueName, ScMsgType.SC_SIMPLE_AGG_ENTITIES_SELF_MSG, ctx.getSelfId(),
                getCustomerId(msg), ScMsgMetaData.EMPTY, ScMsg.EMPTY_STRING);
        nextEntitiesTickId = tickMsg.getId();
        ctx.tellSelf(tickMsg, entitiesCheckPeriod);
    }

    private CustomerId getCustomerId(ScMsg msg) {
        return msg != null ? msg.getCustomerId() : null;
    }

    private long extractTs(ScMsg msg) {
        String ts = msg.getMetaData().getValue("ts");
        if (!StringUtils.isEmpty(ts)) {
            return Long.parseLong(ts);
        } else {
            return msg.getTs();
        }
    }

    private JsonElement extractValue(ScMsg msg) {
        JsonElement jsonElement = JsonParser.parseString(msg.getData());
        if (!jsonElement.isJsonObject()) {
            throw new IllegalArgumentException("Incoming message is not a json object!");
        }
        JsonObject jsonObject = jsonElement.getAsJsonObject();
        if (!jsonObject.has(config.getInputValueKey())) {
            throw new IllegalArgumentException("Incoming message does not contain " + config.getInputValueKey() + "!");
        }
        return checkForNullAndGet(jsonObject);
    }

    JsonElement checkForNullAndGet(JsonObject jsonObject) {
        JsonElement je = jsonObject.get(config.getInputValueKey());
        if (je.isJsonNull()) {
            throw new IllegalArgumentException("Found JSON null for [" + config.getInputValueKey() + "] key!");
        }
        return je;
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
