// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.id.NotificationRuleId;
import com.sconnect.server.common.data.id.NotificationTargetId;
import com.sconnect.server.common.data.id.NotificationTemplateId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.notification.rule.NotificationRule;
import com.sconnect.server.common.data.notification.targets.NotificationTarget;
import com.sconnect.server.common.data.notification.template.NotificationTemplate;
import com.sconnect.server.dao.notification.NotificationRuleService;
import com.sconnect.server.dao.notification.NotificationTargetService;
import com.sconnect.server.dao.notification.NotificationTemplateService;
import com.sconnect.server.gen.edge.v1.NotificationRuleUpdateMsg;
import com.sconnect.server.gen.edge.v1.NotificationTargetUpdateMsg;
import com.sconnect.server.gen.edge.v1.NotificationTemplateUpdateMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
@ScCoreComponent
public class NotificationCloudProcessor extends BaseEdgeProcessor {

    public ListenableFuture<Void> processNotificationRuleMsgFromCloud(TenantId tenantId, NotificationRuleUpdateMsg notificationRuleUpdateMsg) {
        switch (notificationRuleUpdateMsg.getMsgType()) {
            case ENTITY_CREATED_RPC_MESSAGE:
            case ENTITY_UPDATED_RPC_MESSAGE:
                NotificationRule notificationRule = JacksonUtil.fromString(notificationRuleUpdateMsg.getEntity(), NotificationRule.class);
                if (notificationRule == null) {
                    throw new RuntimeException("[{" + tenantId + "}] notificationRuleUpdateMsg {" + notificationRuleUpdateMsg + "} cannot be converted to notification rule");
                }
                NotificationRuleService notificationRuleService = edgeCtx.getNotificationRuleService();
                Optional<NotificationRule> edgeNotificationRule = Optional.ofNullable(notificationRuleService.findNotificationRuleByTenantIdAndName(tenantId, notificationRule.getName()));
                edgeNotificationRule.filter(rule -> !rule.getId().equals(notificationRule.getId()))
                        .ifPresent(rule -> notificationRuleService.deleteNotificationRuleById(tenantId, rule.getId()));

                notificationRuleService.saveNotificationRule(tenantId, notificationRule);
                return Futures.immediateFuture(null);
            case ENTITY_DELETED_RPC_MESSAGE:
                NotificationRuleId notificationRuleId = new NotificationRuleId(new UUID(notificationRuleUpdateMsg.getIdMSB(), notificationRuleUpdateMsg.getIdLSB()));
                NotificationRule notificationRuleToDelete = edgeCtx.getNotificationRuleService().findNotificationRuleById(tenantId, notificationRuleId);
                if (notificationRuleToDelete != null) {
                    edgeCtx.getNotificationRuleService().deleteNotificationRuleById(tenantId, notificationRuleId);
                }
                return Futures.immediateFuture(null);
            default:
                return handleUnsupportedMsgType(notificationRuleUpdateMsg.getMsgType());
        }
    }

    public ListenableFuture<Void> processNotificationTargetMsgFromCloud(TenantId tenantId, NotificationTargetUpdateMsg notificationTargetUpdateMsg) {
        switch (notificationTargetUpdateMsg.getMsgType()) {
            case ENTITY_CREATED_RPC_MESSAGE:
            case ENTITY_UPDATED_RPC_MESSAGE:
                NotificationTarget notificationTarget = JacksonUtil.fromString(notificationTargetUpdateMsg.getEntity(), NotificationTarget.class);
                if (notificationTarget == null) {
                    throw new RuntimeException("[{" + tenantId + "}] notificationTargetUpdateMsg {" + notificationTargetUpdateMsg + "} cannot be converted to notification target");
                }
                NotificationTargetService notificationTargetService = edgeCtx.getNotificationTargetService();
                Optional<NotificationTarget> edgeNotificationTarget = Optional.ofNullable(notificationTargetService.findNotificationTargetByTenantIdAndName(tenantId, notificationTarget.getName()));
                edgeNotificationTarget.filter(target -> !target.getId().equals(notificationTarget.getId()))
                        .ifPresent(target -> notificationTargetService.deleteNotificationTargetById(tenantId, target.getId()));

                notificationTargetService.saveNotificationTarget(tenantId, notificationTarget);
                return Futures.immediateFuture(null);
            case ENTITY_DELETED_RPC_MESSAGE:
                NotificationTargetId notificationTargetId = new NotificationTargetId(new UUID(notificationTargetUpdateMsg.getIdMSB(), notificationTargetUpdateMsg.getIdLSB()));
                NotificationTarget notificationTargetToDelete = edgeCtx.getNotificationTargetService().findNotificationTargetById(tenantId, notificationTargetId);
                if (notificationTargetToDelete != null) {
                    edgeCtx.getNotificationTargetService().deleteNotificationTargetById(tenantId, notificationTargetId);
                }
                return Futures.immediateFuture(null);
            default:
                return handleUnsupportedMsgType(notificationTargetUpdateMsg.getMsgType());
        }
    }

    public ListenableFuture<Void> processNotificationTemplateMsgFromCloud(TenantId tenantId, NotificationTemplateUpdateMsg notificationTemplateUpdateMsg) {
        switch (notificationTemplateUpdateMsg.getMsgType()) {
            case ENTITY_CREATED_RPC_MESSAGE:
            case ENTITY_UPDATED_RPC_MESSAGE:
                NotificationTemplate notificationTemplate = JacksonUtil.fromString(notificationTemplateUpdateMsg.getEntity(), NotificationTemplate.class);
                if (notificationTemplate == null) {
                    throw new RuntimeException("[{" + tenantId + "}] notificationTemplateUpdateMsg {" + notificationTemplateUpdateMsg + "} cannot be converted to notification template");
                }
                NotificationTemplateService notificationTemplateService = edgeCtx.getNotificationTemplateService();
                Optional<NotificationTemplate> edgeNotificationTemplate = Optional.ofNullable(notificationTemplateService.findNotificationTemplateByTenantIdAndName(tenantId, notificationTemplate.getName()));
                edgeNotificationTemplate.filter(template -> !template.getId().equals(notificationTemplate.getId()))
                        .ifPresent(template -> notificationTemplateService.deleteNotificationTemplateById(tenantId, template.getId()));

                notificationTemplateService.saveNotificationTemplate(tenantId, notificationTemplate);
                return Futures.immediateFuture(null);
            case ENTITY_DELETED_RPC_MESSAGE:
                NotificationTemplateId notificationTemplateId = new NotificationTemplateId(new UUID(notificationTemplateUpdateMsg.getIdMSB(), notificationTemplateUpdateMsg.getIdLSB()));
                NotificationTemplate notificationTemplateToDelete = edgeCtx.getNotificationTemplateService().findNotificationTemplateById(tenantId, notificationTemplateId);
                if (notificationTemplateToDelete != null) {
                    edgeCtx.getNotificationTemplateService().deleteNotificationTemplateById(tenantId, notificationTemplateId);
                }
                return Futures.immediateFuture(null);
            default:
                return handleUnsupportedMsgType(notificationTemplateUpdateMsg.getMsgType());
        }
    }

}
