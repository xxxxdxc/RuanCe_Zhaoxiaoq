// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.alarm;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.gson.JsonObject;
import com.sconnect.rule.engine.analytics.latest.ScAbstractLatestNode;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.alarm.AlarmFilter;
import com.sconnect.server.common.data.alarm.AlarmQuery;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.page.TimePageLink;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RuleNode(
        type = ComponentType.ANALYTICS,
        name = "alarms count (deprecated)",
        configClazz = ScAlarmsCountNodeConfiguration.class,
        version = 2,
        hasQueueName = true,
        nodeDescription = "Periodically counts alarms for entities",
        nodeDetails = "Performs count of alarms for parent entities and child entities if specified with configurable period. " +
                "Generates outgoing messages with alarm count values for each found entity. By default, an outgoing message generates with 'POST_TELEMETRY_REQUEST' type. " +
                "The type of the outgoing messages controls under \"<b>Output message type</b>\" configuration parameter.",
        inEnabled = false,
        configDirective = "scAnalyticsNodeAlarmsCountConfig",
        icon = "functions",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/analytics/alarms-count-deprecated/"
)
public class ScAlarmsCountNode extends ScAbstractLatestNode<ScAlarmsCountNodeConfiguration> {

    @Override
    protected ScAlarmsCountNodeConfiguration loadMapperNodeConfig(ScNodeConfiguration configuration) throws ScNodeException {
        return ScNodeUtils.convert(configuration, ScAlarmsCountNodeConfiguration.class);
    }

    @Override
    protected ScMsgType tickMessageType() {
        return ScMsgType.SC_ALARMS_COUNT_SELF_MSG;
    }

    @Override
    protected Map<EntityId, List<ListenableFuture<Optional<JsonObject>>>> doParentAggregations(ScContext ctx, EntityId parentEntityId) {
        List<EntityId> entityIds = new ArrayList<>();
        entityIds.add(parentEntityId);
        if (this.config.isCountAlarmsForChildEntities()) {
            ListenableFuture<List<EntityId>> childEntityIdsFuture =
                    this.config.getParentEntitiesQuery().getChildEntitiesAsync(ctx, parentEntityId);
            try {
                entityIds.addAll(childEntityIdsFuture.get());
            } catch (Exception e) {
                ScMsg msg = ScMsg.newMsg()
                        .queueName(queueName)
                        .type(outMsgType)
                        .originator(parentEntityId)
                        .copyMetaData(ScMsgMetaData.EMPTY)
                        .data(ScMsg.EMPTY_STRING)
                        .build();
                ctx.enqueueForTellFailure(msg, "Failed to fetch child entities for parent entity [" + parentEntityId + "]");
            }
        }
        Map<EntityId, List<ListenableFuture<Optional<JsonObject>>>> result = new HashMap<>();
        entityIds.forEach(entityId -> {
            List<ListenableFuture<Optional<JsonObject>>> aggregateFutures = new ArrayList<>();
            JsonObject data = countAlarms(ctx, entityId);
            aggregateFutures.add(Futures.immediateFuture(Optional.of(data)));
            result.put(entityId, aggregateFutures);
        });
        return result;
    }

    private JsonObject countAlarms(ScContext ctx, EntityId entityId) {
        List<AlarmsCountMapping> mappings = this.config.getAlarmsCountMappings();
        List<AlarmFilter> filters = new ArrayList<>();
        for (AlarmsCountMapping mapping : mappings) {
            filters.add(mapping.createAlarmFilter());
        }
        long interval = 0;
        for (AlarmsCountMapping mapping : mappings) {
            if (mapping.getLatestInterval() == 0) {
                interval = 0;
                break;
            } else {
                interval = Math.max(interval, mapping.getLatestInterval());
            }
        }
        TimePageLink pageLink;
        PageLink alarmSearchPageLink = new PageLink(Integer.MAX_VALUE);
        if (interval > 0) {
            pageLink = new TimePageLink(alarmSearchPageLink, System.currentTimeMillis() - interval, null);
        } else {
            pageLink = new TimePageLink(alarmSearchPageLink, null, null);
        }
        AlarmQuery alarmQuery = new AlarmQuery(entityId, pageLink, null, null, null, false);
        List<Long> alarmCounts = ctx.getAlarmService().findAlarmCounts(ctx.getTenantId(), alarmQuery, filters);
        JsonObject obj = new JsonObject();
        for (int i = 0; i < mappings.size(); i++) {
            obj.addProperty(mappings.get(i).getTarget(), alarmCounts.get(i));
        }
        return obj;
    }

}
