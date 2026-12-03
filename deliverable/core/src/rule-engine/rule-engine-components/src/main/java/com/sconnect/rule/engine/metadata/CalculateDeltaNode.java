// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import org.springframework.util.ConcurrentReferenceHashMap;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.util.SemaphoreWithScMsgQueue;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@RuleNode(
        type = ComponentType.ENRICHMENT,
        name = "calculate delta",
        version = 1,
        relationTypes = {ScNodeConnectionType.SUCCESS, ScNodeConnectionType.FAILURE, ScNodeConnectionType.OTHER},
        configClazz = CalculateDeltaNodeConfiguration.class,
        nodeDescription = "Calculates delta and amount of time passed between previous timeseries key reading " +
                "and current value for this key from the incoming message",
        nodeDetails = "Useful for metering use cases, when you need to calculate consumption based on pulse counter reading.<br><br>" +
                "Output connections: <code>Success</code>, <code>Other</code> or <code>Failure</code>.",
        configDirective = "scEnrichmentNodeCalculateDeltaConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/enrichment/calculate-delta/"
)
public class CalculateDeltaNode implements ScNode {

    private Map<EntityId, ValueWithTs> cache;
    private Map<EntityId, SemaphoreWithScMsgQueue> locks;

    private CalculateDeltaNodeConfiguration config;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        this.config = ScNodeUtils.convert(configuration, CalculateDeltaNodeConfiguration.class);
        if (StringUtils.isBlank(config.getInputValueKey())) {
            throw new ScNodeException("Input value key should be specified!", true);
        }
        if (StringUtils.isBlank(config.getOutputValueKey())) {
            throw new ScNodeException("Output value key should be specified!", true);
        }
        if (config.isAddPeriodBetweenMsgs() && StringUtils.isBlank(config.getPeriodValueKey())) {
            throw new ScNodeException("Period value key should be specified!", true);
        }
        locks = new ConcurrentReferenceHashMap<>(16, ConcurrentReferenceHashMap.ReferenceType.WEAK);
        if (config.isUseCache()) {
            cache = new ConcurrentReferenceHashMap<>(16, ConcurrentReferenceHashMap.ReferenceType.SOFT);
        }
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        if (!msg.isTypeOf(ScMsgType.POST_TELEMETRY_REQUEST)) {
            ctx.tellNext(msg, ScNodeConnectionType.OTHER);
            return;
        }
        JsonNode msgData = JacksonUtil.toJsonNode(msg.getData());
        if (msgData == null || !msgData.has(config.getInputValueKey())) {
            ctx.tellNext(msg, ScNodeConnectionType.OTHER);
            return;
        }
        locks.computeIfAbsent(msg.getOriginator(), SemaphoreWithScMsgQueue::new)
                .addToQueueAndTryProcess(msg, ctx, this::processMsgAsync);
    }

    @Override
    public void destroy() {
        locks.clear();
        if (config.isUseCache()) {
            cache.clear();
        }
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        boolean hasChanges = false;
        switch (fromVersion) {
            case 0:
                String excludeZeroDeltas = "excludeZeroDeltas";
                if (!oldConfiguration.has(excludeZeroDeltas)) {
                    hasChanges = true;
                    ((ObjectNode) oldConfiguration).put(excludeZeroDeltas, false);
                }
                break;
            default:
                break;
        }
        return new ScPair<>(hasChanges, oldConfiguration);
    }

    private ListenableFuture<ValueWithTs> fetchLatestValueAsync(ScContext ctx, EntityId entityId) {
        return Futures.transform(ctx.getTimeseriesService().findLatest(ctx.getTenantId(), entityId, config.getInputValueKey()),
                tsKvEntryOpt -> tsKvEntryOpt.map(this::extractValue).orElse(null), MoreExecutors.directExecutor());
    }

    private ValueWithTs extractValue(TsKvEntry kvEntry) {
        if (kvEntry == null || kvEntry.getValue() == null) {
            return null;
        }
        double result = 0.0;
        long ts = kvEntry.getTs();
        switch (kvEntry.getDataType()) {
            case LONG -> result = kvEntry.getLongValue().get();
            case DOUBLE -> result = kvEntry.getDoubleValue().get();
            case STRING -> {
                try {
                    result = Double.parseDouble(kvEntry.getStrValue().get());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Calculation failed. Unable to parse value [" + kvEntry.getStrValue().get() + "]" +
                            " of telemetry [" + kvEntry.getKey() + "] to Double");
                }
            }
            case BOOLEAN -> throw new IllegalArgumentException("Calculation failed. Boolean values are not supported!");
            case JSON -> throw new IllegalArgumentException("Calculation failed. JSON values are not supported!");
        }
        return new ValueWithTs(ts, result);
    }

    protected ListenableFuture<ScMsg> processMsgAsync(ScContext ctx, ScMsg msg) {
        ListenableFuture<ValueWithTs> latestValueFuture = getLatestFromCacheOrFetchFromDb(ctx, msg);
        return Futures.transform(latestValueFuture, previousData -> {
            ObjectNode json = (ObjectNode) JacksonUtil.toJsonNode(msg.getData());
            double currentValue = json.get(config.getInputValueKey()).asDouble();
            if (config.isUseCache()) {
                cache.put(msg.getOriginator(), new ValueWithTs(msg.getMetaDataTs(), currentValue));
            }
            BigDecimal delta = BigDecimal.valueOf(previousData != null ? currentValue - previousData.value : 0.0);
            if (config.isTellFailureIfDeltaIsNegative() && delta.doubleValue() < 0) {
                throw new IllegalArgumentException("Delta value is negative!");
            }
            if (config.isExcludeZeroDeltas() && delta.doubleValue() == 0) {
                return msg;
            }
            if (config.getRound() != null) {
                delta = delta.setScale(config.getRound(), RoundingMode.HALF_UP);
            }
            if (delta.stripTrailingZeros().scale() > 0) {
                json.put(config.getOutputValueKey(), delta.doubleValue());
            } else {
                json.put(config.getOutputValueKey(), delta.longValueExact());
            }
            if (config.isAddPeriodBetweenMsgs()) {
                long period = previousData != null ? msg.getMetaDataTs() - previousData.ts : 0;
                json.put(config.getPeriodValueKey(), period);
            }
            return msg.transform()
                    .data(JacksonUtil.toString(json))
                    .build();
        }, MoreExecutors.directExecutor());
    }

    private ListenableFuture<ValueWithTs> getLatestFromCacheOrFetchFromDb(ScContext ctx, ScMsg msg) {
        EntityId originator = msg.getOriginator();
        if (config.isUseCache()) {
            ValueWithTs valueWithTs = cache.get(msg.getOriginator());
            return valueWithTs != null ? Futures.immediateFuture(valueWithTs) : fetchLatestValueAsync(ctx, originator);
        }
        return fetchLatestValueAsync(ctx, originator);
    }

    private record ValueWithTs(long ts, double value) {}

}
