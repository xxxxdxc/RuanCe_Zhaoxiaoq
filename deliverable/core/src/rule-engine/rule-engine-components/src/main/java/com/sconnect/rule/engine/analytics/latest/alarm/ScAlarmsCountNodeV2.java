// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.alarm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.alarm.AlarmFilter;
import com.sconnect.server.common.data.alarm.AlarmInfo;
import com.sconnect.server.common.data.alarm.AlarmQuery;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.page.TimePageLink;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.sconnect.server.common.data.DataConstants.QUEUE_NAME;

@Slf4j
@RuleNode(
        type = ComponentType.ANALYTICS,
        name = "alarms count",
        configClazz = ScAlarmsCountNodeV2Configuration.class,
        version = 2,
        hasQueueName = true,
        nodeDescription = "Counts alarms by msg originator",
        nodeDetails = "Performs count of alarms for originator and for propagation entities if specified. " +
                "Generates outgoing messages with alarm count values for each found entity. By default, an outgoing message generates with 'POST_TELEMETRY_REQUEST' type. " +
                "The type of the outgoing messages controls under \"<b>Output message type</b>\" configuration parameter.",
        configDirective = "scAnalyticsNodeAlarmsCountV2Config",
        icon = "functions",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/analytics/alarms-count/"
)
public class ScAlarmsCountNodeV2 implements ScNode {

    private static final List<String> ALARM_FIELDS = List.of("originator", "severity", "status", "ackTs", "clearTs", "details");

    private ScAlarmsCountNodeV2Configuration config;
    private String queueName;
    private String outMsgType;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        this.config = ScNodeUtils.convert(configuration, ScAlarmsCountNodeV2Configuration.class);
        this.queueName = ctx.getQueueName();
        this.outMsgType = StringUtils.isNotBlank(config.getOutMsgType()) ? config.getOutMsgType() : ScMsgType.POST_TELEMETRY_REQUEST.name();
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        Alarm alarm = null;
        var processAlarmsCount = false;
        if (msg.isTypeOneOf(ScMsgType.ENTITY_CREATED, ScMsgType.ENTITY_UPDATED)) {
            if (msg.getOriginator().getEntityType().equals(EntityType.ALARM)) {
                alarm = convertMsgDataToAlarm(msg);
                processAlarmsCount = true;
            } else {
                JsonNode jsonData = JacksonUtil.toJsonNode(msg.getData());
                var msgDataHasAlarmFields = ALARM_FIELDS.stream().allMatch(jsonData::has);
                if (msgDataHasAlarmFields) {
                    alarm = JacksonUtil.treeToValue(jsonData, AlarmInfo.class);
                    log.debug("[{}] Msg data was successfully parsed to alarm object {}", ctx.getTenantId(), alarm);
                    processAlarmsCount = true;
                }
            }
        } else if (msg.isTypeOneOf(ScMsgType.ALARM, ScMsgType.ALARM_CREATED, ScMsgType.ALARM_UPDATED,
                ScMsgType.ALARM_SEVERITY_UPDATED, ScMsgType.ALARM_ACK, ScMsgType.ALARM_CLEAR)) {
            alarm = convertMsgDataToAlarm(msg);
            processAlarmsCount = true;
        }

        if (processAlarmsCount) {
            process(ctx, msg, alarm);
        } else {
            ctx.tellSuccess(msg);
        }
    }

    private AlarmInfo convertMsgDataToAlarm(ScMsg msg) {
        return JacksonUtil.fromString(msg.getData(), AlarmInfo.class);
    }

    private void process(ScContext ctx, ScMsg msg, Alarm alarm) {
        if (alarm == null) {
            ctx.tellFailure(msg, new RuntimeException("Failed to process alarms count since the msg data could not be converted to alarm!"));
            return;
        }
        Map<EntityId, ObjectNode> result = new HashMap<>();
        getPropagationEntityIds(ctx, alarm).forEach(entityId -> result.put(entityId, countAlarms(ctx, entityId)));

        String dataTs = Long.toString(System.currentTimeMillis());

        result.forEach((entityId, data) -> {
            ScMsgMetaData metaData = new ScMsgMetaData();
            metaData.putValue("ts", dataTs);
            ScMsg newMsg = ScMsg.newMsg()
                    .queueName(queueName)
                    .type(outMsgType)
                    .originator(entityId)
                    .copyMetaData(metaData)
                    .data(JacksonUtil.toString(data))
                    .build();
            ctx.enqueueForTellNext(newMsg, ScNodeConnectionType.SUCCESS);
        });
        ctx.ack(msg);
    }

    private Set<EntityId> getPropagationEntityIds(ScContext ctx, Alarm alarm) {
        if (config.isCountAlarmsForPropagationEntities() && (alarm.isPropagate() || alarm.isPropagateToOwner() || alarm.isPropagateToOwnerHierarchy() || alarm.isPropagateToTenant())) {
            Set<EntityId> propagationEntityIds = ctx.getAlarmService().getPropagationEntityIds(alarm, config.getPropagationEntityTypes());
            propagationEntityIds.add(alarm.getOriginator());
            return propagationEntityIds;
        } else {
            return Collections.singleton(alarm.getOriginator());
        }
    }

    private ObjectNode countAlarms(ScContext ctx, EntityId entityId) {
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
        ObjectNode obj = JacksonUtil.newObjectNode();
        for (int i = 0; i < mappings.size(); i++) {
            obj.put(mappings.get(i).getTarget(), alarmCounts.get(i));
        }
        return obj;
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
