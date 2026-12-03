// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.edge.ScPushToCloudHandler;
import com.sconnect.rule.engine.api.edge.ScPushToCloudHandlerHolder;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.dao.cloud.CloudEventService;

import java.util.List;
import java.util.Map;

/**
 * Turns messages of the edge "push to cloud" rule node into cloud events of the local upload queue.
 * <p>
 * The rule node itself is part of the shared rule engine components, the runtime dependent part is
 * registered here because rule node instances are created reflectively for every actor.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PushToCloudHandler implements ScPushToCloudHandler {

    private final CloudEventService cloudEventService;

    @PostConstruct
    public void init() {
        ScPushToCloudHandlerHolder.register(this);
    }

    @PreDestroy
    public void destroy() {
        ScPushToCloudHandlerHolder.unregister(this);
    }

    @Override
    public ListenableFuture<Void> pushToCloud(TenantId tenantId, ScMsg msg, String defaultScope) {
        try {
            EdgeEventActionType action = resolveAction(msg);
            EntityId entityId = isAlarmMsg(msg) ? resolveAlarmId(msg) : msg.getOriginator();
            CloudEventType type = resolveCloudEventType(msg, entityId);
            JsonNode body = buildEntityBody(msg, action, defaultScope);
            CloudEvent cloudEvent = new CloudEvent(tenantId, action, entityId.getId(), type, body, null);
            log.trace("[{}] saving cloud event [{}]", tenantId, cloudEvent);
            if (EdgeEventActionType.TIMESERIES_UPDATED == action) {
                return cloudEventService.saveTsKvAsync(cloudEvent);
            }
            return cloudEventService.saveAsync(cloudEvent);
        } catch (Exception e) {
            return Futures.immediateFailedFuture(e);
        }
    }

    private EdgeEventActionType resolveAction(ScMsg msg) {
        String msgType = msg.getType();
        if (msg.isTypeOneOf(ScMsgType.POST_TELEMETRY_REQUEST, ScMsgType.TIMESERIES_UPDATED,
                ScMsgType.CONNECT_EVENT, ScMsgType.DISCONNECT_EVENT,
                ScMsgType.ACTIVITY_EVENT, ScMsgType.INACTIVITY_EVENT)) {
            return EdgeEventActionType.TIMESERIES_UPDATED;
        } else if (msg.isTypeOneOf(ScMsgType.ALARM, ScMsgType.ALARM_CREATED, ScMsgType.ALARM_UPDATED,
                ScMsgType.ALARM_SEVERITY_UPDATED)) {
            return resolveAlarmAction(msg);
        } else if (msg.isTypeOf(ScMsgType.ATTRIBUTES_UPDATED)) {
            return EdgeEventActionType.ATTRIBUTES_UPDATED;
        } else if (msg.isTypeOf(ScMsgType.POST_ATTRIBUTES_REQUEST)) {
            return EdgeEventActionType.POST_ATTRIBUTES;
        } else if (msg.isTypeOf(ScMsgType.ATTRIBUTES_DELETED)) {
            return EdgeEventActionType.ATTRIBUTES_DELETED;
        } else if (msg.isTypeOneOf(ScMsgType.ALARM_ACK, ScMsgType.ALARM_CLEAR)) {
            return EdgeEventActionType.valueOf(msgType);
        } else if (msg.isTypeOf(ScMsgType.TO_SERVER_RPC_REQUEST)) {
            return EdgeEventActionType.RPC_CALL;
        }
        throw new IllegalArgumentException("Unsupported msg type: " + msgType);
    }

    private EdgeEventActionType resolveAlarmAction(ScMsg msg) {
        if (Boolean.parseBoolean(msg.getMetaData().getValue(DataConstants.IS_NEW_ALARM))) {
            return EdgeEventActionType.ADDED;
        } else if (Boolean.parseBoolean(msg.getMetaData().getValue(DataConstants.IS_CLEARED_ALARM))) {
            return EdgeEventActionType.ALARM_CLEAR;
        }
        return EdgeEventActionType.UPDATED;
    }

    private boolean isAlarmMsg(ScMsg msg) {
        return msg.isTypeOneOf(ScMsgType.ALARM, ScMsgType.ALARM_CREATED, ScMsgType.ALARM_UPDATED,
                ScMsgType.ALARM_SEVERITY_UPDATED, ScMsgType.ALARM_ACK, ScMsgType.ALARM_CLEAR);
    }

    private EntityId resolveAlarmId(ScMsg msg) {
        Alarm alarm = JacksonUtil.fromString(msg.getData(), Alarm.class);
        if (alarm == null) {
            throw new IllegalArgumentException("Can't parse alarm from msg data: " + msg.getData());
        }
        return alarm.getId();
    }

    private CloudEventType resolveCloudEventType(ScMsg msg, EntityId entityId) {
        if (isAlarmMsg(msg)) {
            return CloudEventType.ALARM;
        }
        try {
            return CloudEventType.valueOf(entityId.getEntityType().name());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unsupported originator type for push to cloud: " + entityId.getEntityType());
        }
    }

    private JsonNode buildEntityBody(ScMsg msg, EdgeEventActionType action, String defaultScope) {
        ObjectNode body = JacksonUtil.newObjectNode();
        switch (action) {
            case ATTRIBUTES_UPDATED, POST_ATTRIBUTES -> {
                body.set("kv", JacksonUtil.toJsonNode(msg.getData()));
                body.put("ts", msg.getMetaDataTs());
                body.put(DataConstants.SCOPE, getScope(msg.getMetaData().getData(), defaultScope));
                if (EdgeEventActionType.POST_ATTRIBUTES == action) {
                    body.put("isPostAttributes", true);
                }
            }
            case ATTRIBUTES_DELETED -> {
                JsonNode dataJson = JacksonUtil.toJsonNode(msg.getData());
                List<String> keys = JacksonUtil.convertValue(dataJson.get("attributes"), new TypeReference<List<String>>() {
                });
                body.set("keys", JacksonUtil.valueToTree(keys));
                body.put(DataConstants.SCOPE, getScope(msg.getMetaData().getData(), defaultScope));
            }
            case TIMESERIES_UPDATED -> {
                body.set("data", JacksonUtil.toJsonNode(msg.getData()));
                body.put("ts", msg.getMetaDataTs());
            }
            default -> {
                // alarm events do not carry an entity body, the cloud reloads the alarm by its id
            }
        }
        return body;
    }

    private String getScope(Map<String, String> metadata, String defaultScope) {
        String scope = metadata.get(DataConstants.SCOPE);
        if (StringUtils.isEmpty(scope)) {
            scope = defaultScope;
        }
        return scope;
    }

}
