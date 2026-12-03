// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.sync.ie.importing.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.DeviceProfileId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.NotificationRuleId;
import com.sconnect.server.common.data.id.NotificationTargetId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UUIDBased;
import com.sconnect.server.common.data.notification.rule.DefaultNotificationRuleRecipientsConfig;
import com.sconnect.server.common.data.notification.rule.EscalatedNotificationRuleRecipientsConfig;
import com.sconnect.server.common.data.notification.rule.NotificationRule;
import com.sconnect.server.common.data.notification.rule.NotificationRuleRecipientsConfig;
import com.sconnect.server.common.data.notification.rule.trigger.config.DeviceActivityNotificationRuleTriggerConfig;
import com.sconnect.server.common.data.notification.rule.trigger.config.EdgeCommunicationFailureNotificationRuleTriggerConfig;
import com.sconnect.server.common.data.notification.rule.trigger.config.EdgeConnectionNotificationRuleTriggerConfig;
import com.sconnect.server.common.data.notification.rule.trigger.config.IntegrationLifecycleEventNotificationRuleTriggerConfig;
import com.sconnect.server.common.data.notification.rule.trigger.config.NotificationRuleTriggerConfig;
import com.sconnect.server.common.data.notification.rule.trigger.config.NotificationRuleTriggerType;
import com.sconnect.server.common.data.notification.rule.trigger.config.RuleEngineComponentLifecycleEventNotificationRuleTriggerConfig;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.dao.notification.NotificationRuleService;
import com.sconnect.server.dao.service.ConstraintValidator;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesImportCtx;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@ScCoreComponent
@RequiredArgsConstructor
public class NotificationRuleImportService extends BaseEntityImportService<NotificationRuleId, NotificationRule, EntityExportData<NotificationRule>> {

    private final NotificationRuleService notificationRuleService;

    @Override
    protected void setOwner(TenantId tenantId, NotificationRule notificationRule, IdProvider idProvider) {
        notificationRule.setTenantId(tenantId);
    }

    @Override
    protected NotificationRule prepare(EntitiesImportCtx ctx, NotificationRule notificationRule, NotificationRule oldNotificationRule, EntityExportData<NotificationRule> exportData, IdProvider idProvider) {
        notificationRule.setTemplateId(idProvider.getInternalId(notificationRule.getTemplateId()));

        NotificationRuleTriggerConfig ruleTriggerConfig = notificationRule.getTriggerConfig();
        NotificationRuleTriggerType triggerType = ruleTriggerConfig.getTriggerType();
        switch (triggerType) {
            case DEVICE_ACTIVITY: {
                DeviceActivityNotificationRuleTriggerConfig triggerConfig = (DeviceActivityNotificationRuleTriggerConfig) ruleTriggerConfig;
                Set<UUID> devices = triggerConfig.getDevices();
                if (devices != null) {
                    triggerConfig.setDevices(devices.stream().map(DeviceId::new)
                            .map(idProvider::getInternalId).map(UUIDBased::getId)
                            .collect(Collectors.toSet()));
                }

                Set<UUID> deviceProfiles = triggerConfig.getDeviceProfiles();
                if (deviceProfiles != null) {
                    triggerConfig.setDeviceProfiles(deviceProfiles.stream().map(DeviceProfileId::new)
                            .map(idProvider::getInternalId).map(UUIDBased::getId)
                            .collect(Collectors.toSet()));
                }
                break;
            }
            case RULE_ENGINE_COMPONENT_LIFECYCLE_EVENT: {
                RuleEngineComponentLifecycleEventNotificationRuleTriggerConfig triggerConfig = (RuleEngineComponentLifecycleEventNotificationRuleTriggerConfig) ruleTriggerConfig;
                Set<UUID> ruleChains = triggerConfig.getRuleChains();
                if (ruleChains != null) {
                    triggerConfig.setRuleChains(ruleChains.stream().map(RuleChainId::new)
                            .map(idProvider::getInternalId).map(UUIDBased::getId)
                            .collect(Collectors.toSet()));
                }
                break;
            }
            case INTEGRATION_LIFECYCLE_EVENT: {
                IntegrationLifecycleEventNotificationRuleTriggerConfig triggerConfig = (IntegrationLifecycleEventNotificationRuleTriggerConfig) ruleTriggerConfig;
                Set<UUID> integrations = triggerConfig.getIntegrations();
                if (integrations != null) {
                    triggerConfig.setIntegrations(integrations.stream().map(IntegrationId::new)
                            .map(idProvider::getInternalId).map(UUIDBased::getId)
                            .collect(Collectors.toSet()));
                }
                break;
            }
            case EDGE_CONNECTION: {
                EdgeConnectionNotificationRuleTriggerConfig triggerConfig = (EdgeConnectionNotificationRuleTriggerConfig) ruleTriggerConfig;
                triggerConfig.setEdges(null);
                break;
            }
            case EDGE_COMMUNICATION_FAILURE: {
                EdgeCommunicationFailureNotificationRuleTriggerConfig triggerConfig = (EdgeCommunicationFailureNotificationRuleTriggerConfig) ruleTriggerConfig;
                triggerConfig.setEdges(null);
                break;
            }
        }
        if (!triggerType.isTenantLevel()) {
            throw new IllegalArgumentException("Trigger type " + triggerType + " is not available for tenants");
        }

        NotificationRuleRecipientsConfig ruleRecipientsConfig = notificationRule.getRecipientsConfig();
        switch (triggerType) {
            case ALARM: {
                EscalatedNotificationRuleRecipientsConfig recipientsConfig = (EscalatedNotificationRuleRecipientsConfig) ruleRecipientsConfig;
                Map<Integer, List<UUID>> escalationTable = new LinkedHashMap<>(recipientsConfig.getEscalationTable());
                escalationTable.replaceAll((delay, targets) -> targets.stream()
                        .map(NotificationTargetId::new).map(idProvider::getInternalId)
                        .map(UUIDBased::getId).collect(Collectors.toList()));
                recipientsConfig.setEscalationTable(escalationTable);
                break;
            }
            default: {
                DefaultNotificationRuleRecipientsConfig recipientsConfig = (DefaultNotificationRuleRecipientsConfig) ruleRecipientsConfig;
                List<UUID> targets = recipientsConfig.getTargets().stream()
                        .map(NotificationTargetId::new).map(idProvider::getInternalId)
                        .map(UUIDBased::getId).collect(Collectors.toList());
                recipientsConfig.setTargets(targets);
                break;
            }
        }
        return notificationRule;
    }

    @Override
    protected NotificationRule saveOrUpdate(EntitiesImportCtx ctx, NotificationRule notificationRule, EntityExportData<NotificationRule> exportData, IdProvider idProvider, CompareResult compareResult) {
        ConstraintValidator.validateFields(notificationRule);
        return notificationRuleService.saveNotificationRule(ctx.getTenantId(), notificationRule);
    }

    @Override
    protected void onEntitySaved(User user, NotificationRule savedEntity, NotificationRule oldEntity) {
        entityActionService.logEntityAction(user, savedEntity.getId(), savedEntity, null,
                oldEntity == null ? ActionType.ADDED : ActionType.UPDATED, null);
    }

    @Override
    protected NotificationRule deepCopy(NotificationRule notificationRule) {
        return new NotificationRule(notificationRule);
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.NOTIFICATION_RULE;
    }

}
