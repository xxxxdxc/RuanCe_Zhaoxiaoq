// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.notification;

import com.google.common.util.concurrent.FutureCallback;
import com.sconnect.common.util.DonAsynchron;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.external.ScAbstractExternalNode;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.notification.NotificationRequest;
import com.sconnect.server.common.data.notification.NotificationRequestConfig;
import com.sconnect.server.common.data.notification.NotificationRequestStats;
import com.sconnect.server.common.data.notification.info.RuleEngineOriginatedNotificationInfo;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.Optional;
import java.util.concurrent.ExecutionException;

@RuleNode(
        type = ComponentType.EXTERNAL,
        name = "send notification",
        configClazz = ScNotificationNodeConfiguration.class,
        nodeDescription = "Sends notification to targets using the template",
        nodeDetails = "Will send notification to the specified targets using the template",
        configDirective = "scExternalNodeNotificationConfig",
        icon = "notifications",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/external/send-notification/"
)
public class ScNotificationNode extends ScAbstractExternalNode {

    private ScNotificationNodeConfiguration config;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        super.init(ctx);
        config = ScNodeUtils.convert(configuration, ScNotificationNodeConfiguration.class);
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) throws ExecutionException, InterruptedException, ScNodeException {
        RuleEngineOriginatedNotificationInfo notificationInfo = RuleEngineOriginatedNotificationInfo.builder()
                .msgOriginator(msg.getOriginator())
                .msgCustomerId((CustomerId) Optional.ofNullable(ctx.getPeContext().getOwner(ctx.getTenantId(), msg.getOriginator()))
                        .filter(ownerId -> ownerId instanceof CustomerId).orElse(null))
                .msgMetadata(msg.getMetaData().getData())
                .msgData(JacksonUtil.toFlatMap(JacksonUtil.toJsonNode(msg.getData())))
                .msgType(msg.getType())
                .build();

        NotificationRequest notificationRequest = NotificationRequest.builder()
                .tenantId(ctx.getTenantId())
                .targets(config.getTargets())
                .templateId(config.getTemplateId())
                .info(notificationInfo)
                .additionalConfig(new NotificationRequestConfig())
                .originatorEntityId(ctx.getSelf().getRuleChainId())
                .build();

        var scMsg = ackIfNeeded(ctx, msg);

        var callback = new FutureCallback<NotificationRequestStats>() {
            @Override
            public void onSuccess(NotificationRequestStats stats) {
                ScMsgMetaData metaData = scMsg.getMetaData().copy();
                metaData.putValue("notificationRequestResult", JacksonUtil.toString(stats));
                tellSuccess(ctx, scMsg.transform()
                        .metaData(metaData)
                        .build());
            }

            @Override
            public void onFailure(Throwable e) {
                tellFailure(ctx, scMsg, e);
            }
        };

        var future = ctx.getNotificationExecutor().executeAsync(() ->
                ctx.getNotificationCenter().processNotificationRequest(ctx.getTenantId(), notificationRequest, callback));
        DonAsynchron.withCallback(future, r -> {}, callback::onFailure);
    }

}
