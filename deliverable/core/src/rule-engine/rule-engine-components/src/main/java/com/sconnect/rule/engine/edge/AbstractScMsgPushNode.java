// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.edge;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.ScMsg;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.sconnect.server.common.data.msg.ScMsgType.ACTIVITY_EVENT;
import static com.sconnect.server.common.data.msg.ScMsgType.ALARM;
import static com.sconnect.server.common.data.msg.ScMsgType.ALARM_ACK;
import static com.sconnect.server.common.data.msg.ScMsgType.ALARM_CLEAR;
import static com.sconnect.server.common.data.msg.ScMsgType.ALARM_CREATED;
import static com.sconnect.server.common.data.msg.ScMsgType.ALARM_SEVERITY_UPDATED;
import static com.sconnect.server.common.data.msg.ScMsgType.ALARM_UPDATED;
import static com.sconnect.server.common.data.msg.ScMsgType.ATTRIBUTES_DELETED;
import static com.sconnect.server.common.data.msg.ScMsgType.ATTRIBUTES_UPDATED;
import static com.sconnect.server.common.data.msg.ScMsgType.CONNECT_EVENT;
import static com.sconnect.server.common.data.msg.ScMsgType.DISCONNECT_EVENT;
import static com.sconnect.server.common.data.msg.ScMsgType.INACTIVITY_EVENT;
import static com.sconnect.server.common.data.msg.ScMsgType.POST_ATTRIBUTES_REQUEST;
import static com.sconnect.server.common.data.msg.ScMsgType.POST_TELEMETRY_REQUEST;
import static com.sconnect.server.common.data.msg.ScMsgType.TIMESERIES_UPDATED;
import static com.sconnect.server.common.data.msg.ScMsgType.TO_SERVER_RPC_REQUEST;

@Slf4j
public abstract class AbstractScMsgPushNode<T extends BaseScMsgPushNodeConfiguration, S, U> implements ScNode {

    protected T config;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        this.config = ScNodeUtils.convert(configuration, getConfigClazz());
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        if (getIgnoredMessageSource().equalsIgnoreCase(msg.getMetaData().getValue(DataConstants.MSG_SOURCE_KEY))) {
            log.debug("Ignoring msg from the {}, msg [{}]", getIgnoredMessageSource(), msg);
            ctx.ack(msg);
            return;
        }
        if (isSupportedMsgType(msg)) {
            processMsg(ctx, msg);
        } else {
            String errMsg = String.format("Unsupported msg type %s", msg.getType());
            log.debug(errMsg);
            ctx.tellFailure(msg, new RuntimeException(errMsg));
        }
    }

    protected S buildEvent(ScMsg msg, ScContext ctx) {
        if (msg.isTypeOneOf(ALARM, ALARM_CREATED, ALARM_UPDATED, ALARM_SEVERITY_UPDATED)) {
            EdgeEventActionType actionType = getAlarmActionType(msg);
            return buildEvent(ctx.getTenantId(), actionType, getUUIDFromMsgData(msg), getAlarmEventType(), null);
        } else if (msg.isTypeOneOf(ALARM_ACK, ALARM_CLEAR)) {
            EdgeEventActionType actionType = EdgeEventActionType.valueOf(msg.getType());
            return buildEvent(ctx.getTenantId(), actionType, getUUIDFromMsgData(msg), getAlarmEventType(), null);
        } else {
            Map<String, String> metadata = msg.getMetaData().getData();
            EdgeEventActionType actionType = getEdgeEventActionTypeByMsgType(msg);
            Map<String, Object> entityBody = new HashMap<>();
            JsonNode dataJson = JacksonUtil.toJsonNode(msg.getData());
            switch (actionType) {
                case ATTRIBUTES_UPDATED, POST_ATTRIBUTES -> {
                    entityBody.put("kv", dataJson);
                    entityBody.put("ts", msg.getMetaDataTs());
                    entityBody.put(DataConstants.SCOPE, getScope(metadata));
                    if (EdgeEventActionType.POST_ATTRIBUTES.equals(actionType)) {
                        entityBody.put("isPostAttributes", true);
                    }
                }
                case ATTRIBUTES_DELETED -> {
                    List<String> keys = JacksonUtil.convertValue(dataJson.get("attributes"), new TypeReference<>() {
                    });
                    entityBody.put("keys", keys);
                    entityBody.put(DataConstants.SCOPE, getScope(metadata));
                }
                case TIMESERIES_UPDATED -> {
                    entityBody.put("data", dataJson);
                    entityBody.put("ts", msg.getMetaDataTs());
                }
            }
            return buildEvent(ctx.getTenantId(),
                    actionType,
                    msg.getOriginator().getId(),
                    getEventTypeByEntityType(msg.getOriginator().getEntityType()),
                    JacksonUtil.valueToTree(entityBody));
        }
    }

    private static EdgeEventActionType getAlarmActionType(ScMsg msg) {
        boolean isNewAlarm = Boolean.parseBoolean(msg.getMetaData().getValue(DataConstants.IS_NEW_ALARM));
        boolean isClearedAlarm = Boolean.parseBoolean(msg.getMetaData().getValue(DataConstants.IS_CLEARED_ALARM));
        EdgeEventActionType eventAction;
        if (isNewAlarm) {
            eventAction = EdgeEventActionType.ADDED;
        } else if (isClearedAlarm) {
            eventAction = EdgeEventActionType.ALARM_CLEAR;
        } else {
            eventAction = EdgeEventActionType.UPDATED;
        }
        return eventAction;
    }

    abstract S buildEvent(TenantId tenantId, EdgeEventActionType eventAction, UUID entityId, U eventType, JsonNode entityBody);

    abstract U getEventTypeByEntityType(EntityType entityType);

    abstract U getAlarmEventType();

    abstract String getIgnoredMessageSource();

    abstract protected Class<T> getConfigClazz();

    abstract void processMsg(ScContext ctx, ScMsg msg);

    protected UUID getUUIDFromMsgData(ScMsg msg) {
        Alarm alarm = JacksonUtil.fromString(msg.getData(), Alarm.class);
        return alarm != null ? alarm.getUuidId() : null;
    }

    protected String getScope(Map<String, String> metadata) {
        String scope = metadata.get(DataConstants.SCOPE);
        if (StringUtils.isEmpty(scope)) {
            scope = config.getScope();
        }
        return scope;
    }

    protected EdgeEventActionType getEdgeEventActionTypeByMsgType(ScMsg msg) {
        EdgeEventActionType actionType;
        if (msg.isTypeOneOf(POST_TELEMETRY_REQUEST, TIMESERIES_UPDATED)) {
            actionType = EdgeEventActionType.TIMESERIES_UPDATED;
        } else if (msg.isTypeOf(ATTRIBUTES_UPDATED)) {
            actionType = EdgeEventActionType.ATTRIBUTES_UPDATED;
        } else if (msg.isTypeOf(POST_ATTRIBUTES_REQUEST)) {
            actionType = EdgeEventActionType.POST_ATTRIBUTES;
        } else if (msg.isTypeOf(ATTRIBUTES_DELETED)) {
            actionType = EdgeEventActionType.ATTRIBUTES_DELETED;
        } else if (msg.isTypeOneOf(CONNECT_EVENT, DISCONNECT_EVENT, ACTIVITY_EVENT, INACTIVITY_EVENT)) {
            String scope = msg.getMetaData().getValue(DataConstants.SCOPE);
            actionType = StringUtils.isEmpty(scope) ?
                    EdgeEventActionType.TIMESERIES_UPDATED : EdgeEventActionType.ATTRIBUTES_UPDATED;
        } else if (msg.isTypeOneOf(ALARM_ACK, ALARM_CLEAR)) {
            actionType = EdgeEventActionType.valueOf(msg.getType());
        } else {
            String type = msg.getType();
            log.warn("Unsupported msg type [{}]", type);
            throw new IllegalArgumentException("Unsupported msg type: " + type);
        }
        return actionType;
    }

    protected boolean isSupportedMsgType(ScMsg msg) {
        return msg.isTypeOneOf(POST_TELEMETRY_REQUEST, POST_ATTRIBUTES_REQUEST, ATTRIBUTES_UPDATED, ATTRIBUTES_DELETED, TIMESERIES_UPDATED,
                ALARM, ALARM_CREATED, ALARM_UPDATED, ALARM_SEVERITY_UPDATED, ALARM_ACK, ALARM_CLEAR, CONNECT_EVENT,
                DISCONNECT_EVENT, ACTIVITY_EVENT, INACTIVITY_EVENT, TO_SERVER_RPC_REQUEST);
    }

}
