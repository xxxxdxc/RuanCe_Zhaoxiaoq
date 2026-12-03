// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.edge;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.edge.ScPushToCloudHandler;
import com.sconnect.rule.engine.api.edge.ScPushToCloudHandlerHolder;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.rule.RuleChainType;
import com.sconnect.server.common.msg.ScMsg;

import java.util.UUID;

@Slf4j
@RuleNode(
        type = ComponentType.ACTION,
        name = "push to cloud",
        configClazz = ScMsgPushToCloudNodeConfiguration.class,
        nodeDescription = "Pushes messages from edge to cloud",
        nodeDetails = "Push messages from edge to cloud. " +
                "This node used only on edge to push messages from edge to cloud. " +
                "Once message arrived into this node it’s going to be converted into cloud event and saved to the local database. " +
                "Node doesn't push messages directly to cloud, but stores event(s) in the cloud queue. " +
                "Supports next message types:" +
                "<br><code>POST_TELEMETRY_REQUEST</code>" +
                "<br><code>POST_ATTRIBUTES_REQUEST</code>" +
                "<br><code>ATTRIBUTES_UPDATED</code>" +
                "<br><code>ATTRIBUTES_DELETED</code>" +
                "<br><code>ALARM</code><br><br>" +
                "Message will be routed via <b>Failure</b> route if node was not able to save cloud event to database or unsupported originator type/message type arrived. " +
                "In case successful storage cloud event to database message will be routed via <b>Success</b> route.",
        configDirective = "scActionNodePushToCloudConfig",
        icon = "cloud_upload",
        ruleChainTypes = RuleChainType.EDGE,
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/push-to-cloud/"
)
public class ScMsgPushToCloudNode extends AbstractScMsgPushNode<ScMsgPushToCloudNodeConfiguration, Object, Object> {

    // Implementation of this node is done on the Edge

    @Override
    Object buildEvent(TenantId tenantId, EdgeEventActionType eventAction, UUID entityId, Object eventType, JsonNode entityBody) {
        return null;
    }

    @Override
    Object getEventTypeByEntityType(EntityType entityType) {
        return CloudEventType.valueOf(entityType.name());
    }

    @Override
    Object getAlarmEventType() {
        return CloudEventType.ALARM;
    }

    @Override
    String getIgnoredMessageSource() {
        // messages that already came from the cloud must not be sent back
        return DataConstants.CLOUD_MSG_SOURCE;
    }

    @Override
    protected Class<ScMsgPushToCloudNodeConfiguration> getConfigClazz() {
        return ScMsgPushToCloudNodeConfiguration.class;
    }

    @Override
    void processMsg(ScContext ctx, ScMsg msg) {
        ScPushToCloudHandler handler = ScPushToCloudHandlerHolder.get();
        if (handler == null) {
            ctx.tellFailure(msg, new IllegalStateException("Push to cloud is not supported by this runtime"));
            return;
        }
        ListenableFuture<Void> future;
        try {
            future = handler.pushToCloud(ctx.getTenantId(), msg, config.getScope());
        } catch (Exception e) {
            log.warn("Failed to store cloud event for msg [{}]", msg, e);
            ctx.tellFailure(msg, e);
            return;
        }
        Futures.addCallback(future, new FutureCallback<>() {
            @Override
            public void onSuccess(@Nullable Void result) {
                ctx.tellSuccess(msg);
            }

            @Override
            public void onFailure(Throwable t) {
                log.warn("Failed to store cloud event for msg [{}]", msg, t);
                ctx.tellFailure(msg, t);
            }
        }, ctx.getDbCallbackExecutor());
    }

}
