// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.telemetry;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.gson.JsonObject;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.rule.engine.analytics.latest.ScAbstractLatestNode;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScriptEngine;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.plugin.ComponentType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Slf4j
@RuleNode(
        type = ComponentType.ANALYTICS,
        name = "aggregate latest (deprecated)",
        configClazz = ScAggLatestTelemetryNodeConfiguration.class,
        version = 2,
        hasQueueName = true,
        nodeDescription = "Periodically aggregates entities attributes or latest timeseries",
        nodeDetails = "Performs aggregation of attributes or latest timeseries fetched from child entities with configurable period. " +
                "Generates outgoing messages with aggregated values for each parent entity. By default, an outgoing message generates with 'POST_TELEMETRY_REQUEST' type. " +
                "The type of the outgoing messages controls under \"<b>Output message type</b>\" configuration parameter.",
        inEnabled = false,
        configDirective = "scAnalyticsNodeAggregateLatestConfig",
        icon = "functions"
)
public class ScAggLatestTelemetryNode extends ScAbstractLatestNode<ScAggLatestTelemetryNodeConfiguration> {

    private final ConcurrentMap<String, ScriptEngine> attributesScriptEngineMap = new ConcurrentHashMap<>();

    @Override
    protected ScAggLatestTelemetryNodeConfiguration loadMapperNodeConfig(ScNodeConfiguration configuration) throws ScNodeException {
        return ScNodeUtils.convert(configuration, ScAggLatestTelemetryNodeConfiguration.class);
    }

    @Override
    protected ScMsgType tickMessageType() {
        return ScMsgType.SC_AGG_LATEST_SELF_MSG;
    }

    @Override
    protected Map<EntityId, List<ListenableFuture<Optional<JsonObject>>>> doParentAggregations(ScContext ctx, EntityId parentEntityId) {
        ListenableFuture<List<EntityId>> childEntityIds = config.getParentEntitiesQuery().getChildEntitiesAsync(ctx, parentEntityId);
        List<ListenableFuture<Optional<JsonObject>>> aggregateFutures = new ArrayList<>();
        config.getAggMappings().forEach(aggMapping -> aggregateFutures.add(aggMapping.aggregate(ctx, attributesScriptEngineMap, childEntityIds)));
        Map<EntityId, List<ListenableFuture<Optional<JsonObject>>>> result = new HashMap<>();
        result.put(parentEntityId, aggregateFutures);
        return result;
    }

    @Override
    public void destroy() {
        super.destroy();
        for (ScriptEngine se : attributesScriptEngineMap.values()) {
            try {
                se.destroy();
            } catch (Exception e) {
                log.warn("Failed to destroy script engine", e);
            }
        }
        attributesScriptEngineMap.clear();
    }

}
