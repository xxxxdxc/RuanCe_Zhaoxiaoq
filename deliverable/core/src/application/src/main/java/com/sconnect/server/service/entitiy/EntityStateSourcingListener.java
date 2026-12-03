// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy;

import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.JobManager;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.ApiUsageState;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.cf.CalculatedField;
import com.sconnect.server.common.data.cf.CalculatedFieldType;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.data.job.Job;
import com.sconnect.server.common.data.job.JobStatus;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.notification.NotificationRequest;
import com.sconnect.server.common.data.pat.ApiKey;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.common.data.rule.RuleChain;
import com.sconnect.server.common.data.rule.RuleChainType;
import com.sconnect.server.common.data.scheduler.SchedulerEvent;
import com.sconnect.server.common.data.secret.Secret;
import com.sconnect.server.common.data.security.DeviceCredentials;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgDataType;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.msg.edge.EdgeEventUpdateMsg;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;
import com.sconnect.server.common.msg.rule.engine.DeviceCredentialsUpdateNotificationMsg;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.dao.edge.EdgeSynchronizationManager;
import com.sconnect.server.dao.eventsourcing.ActionEntityEvent;
import com.sconnect.server.dao.eventsourcing.DeleteEntityEvent;
import com.sconnect.server.dao.eventsourcing.RelationActionEvent;
import com.sconnect.server.dao.eventsourcing.SaveEntityEvent;
import com.sconnect.server.dao.secret.SecretService;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.dao.trendz.TrendzSyncService;
import com.sconnect.server.gen.transport.TransportProtos.EntityActionEventProto;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.service.cf.CalculatedFieldCache;
import com.sconnect.server.service.scheduler.SchedulerService;
import com.sconnect.server.service.sync.versioncontrol.EntitiesVersionControlService;
import com.sconnect.server.service.sync.versioncontrol.GitVersionControlQueueService;
import com.sconnect.server.service.sync.versioncontrol.repository.DefaultScRepositorySettingsService;

import java.util.Optional;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class EntityStateSourcingListener {

    private final TenantService tenantService;
    private final ScClusterService scClusterService;
    private final EdgeSynchronizationManager edgeSynchronizationManager;
    private final JobManager jobManager;
    private final SecretService secretService;
    private final Optional<SchedulerService> schedulerService;
    private final Optional<GitVersionControlQueueService> gitServiceQueue;
    private final Optional<EntitiesVersionControlService> versionControlService;
    private final CalculatedFieldCache calculatedFieldCache;
    private final Optional<TrendzSyncService> trendzSyncService;

    @PostConstruct
    public void init() {
        log.debug("EntityStateSourcingListener initiated");
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void handleEvent(SaveEntityEvent<?> event) {
        if (Boolean.FALSE.equals(event.getBroadcastEvent())) {
            log.trace("Ignoring event {}", event);
            return;
        }

        TenantId tenantId = event.getTenantId();
        EntityId entityId = event.getEntityId();
        if (entityId == null) {
            return;
        }
        EntityType entityType = entityId.getEntityType();
        log.debug("[{}][{}][{}] Handling entity save event: {}", tenantId, entityType, entityId, event);
        boolean isCreated = event.getCreated() != null && event.getCreated();
        ComponentLifecycleEvent lifecycleEvent = isCreated ? ComponentLifecycleEvent.CREATED : ComponentLifecycleEvent.UPDATED;

        switch (entityType) {
            case ASSET -> {
                onAssetUpdate(event.getEntity(), event.getOldEntity());
            }
            case ASSET_PROFILE, ENTITY_VIEW, NOTIFICATION_RULE -> {
                scClusterService.broadcastEntityStateChangeEvent(tenantId, entityId, lifecycleEvent);
            }
            case RULE_CHAIN -> {
                RuleChain ruleChain = (RuleChain) event.getEntity();
                if (RuleChainType.CORE.equals(ruleChain.getType())) {
                    scClusterService.broadcastEntityStateChangeEvent(ruleChain.getTenantId(), ruleChain.getId(), lifecycleEvent);
                }
            }
            case TENANT -> {
                Tenant tenant = (Tenant) event.getEntity();
                onTenantUpdate(tenant, lifecycleEvent);
            }
            case TENANT_PROFILE -> {
                TenantProfile tenantProfile = (TenantProfile) event.getEntity();
                onTenantProfileUpdate(tenantProfile, lifecycleEvent);
            }
            case DEVICE -> {
                onDeviceUpdate(event.getEntity(), event.getOldEntity());
            }
            case DEVICE_PROFILE -> {
                DeviceProfile deviceProfile = (DeviceProfile) event.getEntity();
                onDeviceProfileUpdate(deviceProfile, event.getOldEntity(), isCreated);
            }
            case EDGE -> {
                onEdgeEvent(tenantId, entityId, event.getEntity(), lifecycleEvent);
            }
            case SC_RESOURCE -> {
                ScResource scResource = (ScResource) event.getEntity();
                scClusterService.onResourceChange(scResource, null);
            }
            case API_USAGE_STATE -> {
                ApiUsageState apiUsageState = (ApiUsageState) event.getEntity();
                scClusterService.onApiStateChange(apiUsageState, null);
            }
            case INTEGRATION -> {
                Integration integration = (Integration) event.getEntity();
                if (!integration.isEdgeTemplate()) {
                    scClusterService.broadcastEntityStateChangeEvent(tenantId, integration.getId(), lifecycleEvent);
                }
            }
            case CONVERTER -> {
                Converter converter = (Converter) event.getEntity();
                if (!converter.isEdgeTemplate()) {
                    scClusterService.broadcastEntityStateChangeEvent(tenantId, converter.getId(), lifecycleEvent);
                }
            }
            case CUSTOMER -> {
                scClusterService.onCustomerUpdated((Customer) event.getEntity(), (Customer) event.getOldEntity());
            }
            case USER -> {
                if (!isCreated) {
                    scClusterService.onUserUpdated((User) event.getEntity(), (User) event.getOldEntity());
                }
                scClusterService.broadcastEntityStateChangeEvent(event.getTenantId(), event.getEntityId(), lifecycleEvent);
            }
            case CALCULATED_FIELD -> {
                onCalculatedFieldUpdate(event.getEntity(), event.getOldEntity());
            }
            case JOB -> {
                onJobUpdate((Job) event.getEntity());
            }
            case SECRET -> {
                if (isCreated) {
                    break;
                }
                Secret secret = (Secret) event.getEntity();
                var entities = secretService.findEntitiesBySecret(tenantId, secret);
                entities.forEach((type, entityInfos) -> {
                    if (type == EntityType.RULE_CHAIN || type == EntityType.INTEGRATION) {
                        entityInfos.forEach(entityInfo -> scClusterService.broadcastEntityStateChangeEvent(tenantId, entityInfo.getId(), lifecycleEvent));
                    } else if (type == EntityType.ADMIN_SETTINGS && gitServiceQueue.isPresent() && versionControlService.isPresent()) {
                        entityInfos.stream()
                                .filter(entityInfo -> DefaultScRepositorySettingsService.SETTINGS_KEY.equals(entityInfo.getName())).findFirst()
                                .ifPresent(entityInfo -> {
                                    var vcSettings = versionControlService.get().getVersionControlSettings(tenantId);
                                    gitServiceQueue.get().initRepository(tenantId, vcSettings);
                                });
                    }
                });
            }
            case SCHEDULER_EVENT -> {
                SchedulerEvent schedulerEvent = (SchedulerEvent) event.getEntity();
                if (isCreated) {
                    schedulerService.ifPresent(service -> service.onSchedulerEventAdded(schedulerEvent));
                } else {
                    schedulerService.ifPresent(service -> service.onSchedulerEventUpdated(schedulerEvent));
                }
            }
            case API_KEY -> {
                if (!isCreated) {
                    trendzSyncService.ifPresent(service ->
                            service.performApiKeyRotationSync((ApiKey) event.getEntity(), (ApiKey) event.getOldEntity()));
                }
            }
            default -> {}
        }
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void handleEvent(DeleteEntityEvent<?> event) {
        TenantId tenantId = event.getTenantId();
        EntityId entityId = event.getEntityId();
        if (entityId == null) {
            return;
        }
        EntityType entityType = entityId.getEntityType();
        if (entityType != EntityType.TENANT && !tenantExists(tenantId)) {
            log.debug("[{}] Ignoring DeleteEntityEvent because tenant does not exist: {}", tenantId, event);
            return;
        }
        log.debug("[{}][{}][{}] Handling entity deletion event: {}", tenantId, entityType, entityId, event);

        switch (entityType) {
            case ASSET -> {
                Asset asset = (Asset) event.getEntity();
                scClusterService.onAssetDeleted(tenantId, asset, null);
            }
            case ASSET_PROFILE, ENTITY_VIEW, CUSTOMER, EDGE, NOTIFICATION_RULE, USER -> {
                scClusterService.broadcastEntityStateChangeEvent(tenantId, entityId, ComponentLifecycleEvent.DELETED);
            }
            case NOTIFICATION_REQUEST -> {
                NotificationRequest request = (NotificationRequest) event.getEntity();
                if (request.isScheduled()) {
                    scClusterService.broadcastEntityStateChangeEvent(tenantId, entityId, ComponentLifecycleEvent.DELETED);
                }
            }
            case RULE_CHAIN -> {
                RuleChain ruleChain = (RuleChain) event.getEntity();
                if (RuleChainType.CORE.equals(ruleChain.getType())) {
                    Set<RuleChainId> referencingRuleChainIds = JacksonUtil.fromString(event.getBody(), new TypeReference<>() {
                    });
                    if (referencingRuleChainIds != null) {
                        referencingRuleChainIds.forEach(referencingRuleChainId ->
                                scClusterService.broadcastEntityStateChangeEvent(tenantId, referencingRuleChainId, ComponentLifecycleEvent.UPDATED));
                    }
                    scClusterService.broadcastEntityStateChangeEvent(tenantId, ruleChain.getId(), ComponentLifecycleEvent.DELETED);
                }
            }
            case TENANT -> {
                Tenant tenant = (Tenant) event.getEntity();
                onTenantDeleted(tenant);
            }
            case TENANT_PROFILE -> {
                TenantProfile tenantProfile = (TenantProfile) event.getEntity();
                scClusterService.onTenantProfileDelete(tenantProfile, ScQueueCallback.EMPTY);
            }
            case DEVICE -> {
                Device device = (Device) event.getEntity();
                scClusterService.onDeviceDeleted(tenantId, device, ScQueueCallback.EMPTY);
            }
            case DEVICE_PROFILE -> {
                DeviceProfile deviceProfile = (DeviceProfile) event.getEntity();
                onDeviceProfileDelete(event.getTenantId(), event.getEntityId(), deviceProfile);
            }
            case SC_RESOURCE -> {
                ScResourceInfo scResource = (ScResourceInfo) event.getEntity();
                scClusterService.onResourceDeleted(scResource, ScQueueCallback.EMPTY);
            }
            case CALCULATED_FIELD -> {
                CalculatedField calculatedField = (CalculatedField) event.getEntity();
                scClusterService.onCalculatedFieldDeleted(calculatedField, ScQueueCallback.EMPTY);
            }
            case INTEGRATION -> {
                Integration integration = (Integration) event.getEntity();
                if (!integration.isEdgeTemplate()) {
                    scClusterService.broadcastEntityStateChangeEvent(integration.getTenantId(), integration.getId(), ComponentLifecycleEvent.DELETED);
                }
            }
            case CONVERTER -> {
                Converter converter = (Converter) event.getEntity();
                if (!converter.isEdgeTemplate()) {
                    scClusterService.broadcastEntityStateChangeEvent(tenantId, converter.getId(), ComponentLifecycleEvent.DELETED);
                }
            }
            case SCHEDULER_EVENT -> {
                schedulerService.ifPresent(service -> service.onSchedulerEventDeleted((SchedulerEvent) event.getEntity()));
            }
            default -> {}
        }
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void handleEvent(ActionEntityEvent<?> event) {
        TenantId tenantId = event.getTenantId();
        log.trace("[{}] ActionEntityEvent called: {}", tenantId, event);
        switch (event.getActionType()) {
            case CREDENTIALS_UPDATED -> {
                if (event.getEntityId().getEntityType() == EntityType.DEVICE && event.getEntity() instanceof DeviceCredentials deviceCredentials) {
                    scClusterService.pushMsgToCore(new DeviceCredentialsUpdateNotificationMsg(tenantId,
                            (DeviceId) event.getEntityId(), deviceCredentials), null);
                } else if (event.getEntityId().getEntityType() == EntityType.USER) {
                    scClusterService.broadcastEntityStateChangeEvent(event.getTenantId(), event.getEntityId(), ComponentLifecycleEvent.UPDATED);

                }
            }
            case ASSIGNED_TO_TENANT -> {
                if (event.getEntity() instanceof Device device) {
                    Tenant tenant = JacksonUtil.fromString(event.getBody(), Tenant.class);
                    if (tenant != null) {
                        scClusterService.onDeviceAssignedToTenant(tenant.getId(), device);
                    }
                    pushAssignedFromNotification(tenant, tenantId, device);
                }
            }
            case ALARM_ACK, ALARM_CLEAR, ALARM_DELETE -> {
                if (event.getActionType() == ActionType.ALARM_DELETE && !tenantExists(tenantId)) {
                    return;
                }
                Alarm alarm = (Alarm) event.getEntity();
                if (calculatedFieldCache.hasCalculatedFields(tenantId, alarm.getOriginator(), ctx -> ctx.getCfType() == CalculatedFieldType.ALARM)) {
                    ToCalculatedFieldMsg msg = ToCalculatedFieldMsg.newBuilder()
                            .setEventMsg(toProto(event))
                            .build();
                    scClusterService.pushMsgToCalculatedFields(tenantId, alarm.getOriginator(), msg, new ScQueueCallback() {
                        @Override
                        public void onSuccess(ScQueueMsgMetadata metadata) {}

                        @Override
                        public void onFailure(Throwable t) {
                            log.error("[{}] Failed to push alarm event to CF queue: {}", tenantId, event, t);
                        }
                    });
                }
            }
        }
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void handleEvent(RelationActionEvent relationEvent) {
        EntityRelation relation = relationEvent.getRelation();
        if (CalculatedField.isSupportedRefEntity(relation.getFrom()) && CalculatedField.isSupportedRefEntity(relation.getTo())) {
            if (relationEvent.getActionType() == ActionType.RELATION_ADD_OR_UPDATE) {
                scClusterService.onRelationUpdated(relationEvent.getTenantId(), relation, ScQueueCallback.EMPTY);
            } else if (relationEvent.getActionType() == ActionType.RELATION_DELETED) {
                scClusterService.onRelationDeleted(relationEvent.getTenantId(), relation, ScQueueCallback.EMPTY);
            }
        }
    }

    private void onTenantUpdate(Tenant tenant, ComponentLifecycleEvent lifecycleEvent) {
        scClusterService.onTenantChange(tenant, null);
        scClusterService.broadcastEntityStateChangeEvent(tenant.getId(), tenant.getId(), lifecycleEvent);
    }

    private void onTenantDeleted(Tenant tenant) {
        scClusterService.onTenantDelete(tenant, null);
        scClusterService.broadcastEntityStateChangeEvent(tenant.getId(), tenant.getId(), ComponentLifecycleEvent.DELETED);
    }

    private void onTenantProfileUpdate(TenantProfile tenantProfile, ComponentLifecycleEvent lifecycleEvent) {
        scClusterService.onTenantProfileChange(tenantProfile, null);
        scClusterService.broadcastEntityStateChangeEvent(TenantId.SYS_TENANT_ID, tenantProfile.getId(), lifecycleEvent);
    }

    private void onDeviceProfileUpdate(DeviceProfile deviceProfile, Object oldEntity, boolean isCreated) {
        DeviceProfile oldDeviceProfile = null;
        if (!isCreated) {
            oldDeviceProfile = getOldDeviceProfile(oldEntity);
        }
        scClusterService.onDeviceProfileChange(deviceProfile, oldDeviceProfile, null);
    }

    private DeviceProfile getOldDeviceProfile(Object oldEntity) {
        return oldEntity instanceof DeviceProfile ? (DeviceProfile) oldEntity : null;
    }

    private void onDeviceProfileDelete(TenantId tenantId, EntityId entityId, DeviceProfile deviceProfile) {
        scClusterService.onDeviceProfileDelete(deviceProfile, null);
        scClusterService.broadcastEntityStateChangeEvent(tenantId, entityId, ComponentLifecycleEvent.DELETED);
    }

    private void onDeviceUpdate(Object entity, Object oldEntity) {
        Device device = (Device) entity;
        Device oldDevice = null;
        if (oldEntity instanceof Device) {
            oldDevice = (Device) oldEntity;
        }
        scClusterService.onDeviceUpdated(device, oldDevice);
    }

    private void onAssetUpdate(Object entity, Object oldEntity) {
        Asset asset = (Asset) entity;
        Asset oldAsset = null;
        if (oldEntity instanceof Asset) {
            oldAsset = (Asset) oldEntity;
        }
        scClusterService.onAssetUpdated(asset, oldAsset);
    }

    private void onEdgeEvent(TenantId tenantId, EntityId entityId, Object entity, ComponentLifecycleEvent lifecycleEvent) {
        if (entity instanceof Edge) {
            if (entityId.equals(edgeSynchronizationManager.getEdgeId().get())) {
                return;
            }
            scClusterService.onEdgeStateChangeEvent(new ComponentLifecycleMsg(tenantId, entityId, lifecycleEvent));
        } else if (entity instanceof EdgeEvent edgeEvent) {
            scClusterService.onEdgeEventUpdate(new EdgeEventUpdateMsg(tenantId, edgeEvent.getEdgeId()));
        }
    }

    private void onCalculatedFieldUpdate(Object entity, Object oldEntity) {
        CalculatedField calculatedField = (CalculatedField) entity;
        CalculatedField oldCalculatedField = null;
        if (oldEntity instanceof CalculatedField) {
            oldCalculatedField = (CalculatedField) oldEntity;
        }
        scClusterService.onCalculatedFieldUpdated(calculatedField, oldCalculatedField, ScQueueCallback.EMPTY);
    }

    private void onJobUpdate(Job job) {
        jobManager.onJobUpdate(job);

        ComponentLifecycleEvent event;
        if (job.getStatus() == JobStatus.CANCELLED) {
            event = ComponentLifecycleEvent.STOPPED;
        } else if (job.getStatus() == JobStatus.FAILED) {
            event = ComponentLifecycleEvent.FAILED;
        } else if (job.getStatus() == JobStatus.COMPLETED) {
            event = ComponentLifecycleEvent.UPDATED;
        } else {
            return;
        }
        ComponentLifecycleMsg msg = ComponentLifecycleMsg.builder()
                .tenantId(job.getTenantId())
                .entityId(job.getId())
                .event(event)
                .info(JacksonUtil.newObjectNode()
                        .put("tasksKey", job.getConfiguration().getTasksKey()))
                .build();
        // task processors will add this job to the list of discarded
        scClusterService.broadcast(msg);
    }

    private void pushAssignedFromNotification(Tenant currentTenant, TenantId newTenantId, Device assignedDevice) {
        String data = JacksonUtil.toString(JacksonUtil.valueToTree(assignedDevice));
        if (data != null) {
            ScMsg scMsg = ScMsg.newMsg()
                    .type(ScMsgType.ENTITY_ASSIGNED_FROM_TENANT)
                    .originator(assignedDevice.getId())
                    .customerId(assignedDevice.getCustomerId())
                    .copyMetaData(getMetaDataForAssignedFrom(currentTenant))
                    .dataType(ScMsgDataType.JSON)
                    .data(data)
                    .build();
            scClusterService.pushMsgToRuleEngine(newTenantId, assignedDevice.getId(), scMsg, null);
        }
    }

    private boolean tenantExists(TenantId tenantId) {
        return tenantId.isSysTenantId() || tenantService.tenantExists(tenantId);
    }

    private ScMsgMetaData getMetaDataForAssignedFrom(Tenant tenant) {
        ScMsgMetaData metaData = new ScMsgMetaData();
        metaData.putValue("assignedFromTenantId", tenant.getId().getId().toString());
        metaData.putValue("assignedFromTenantName", tenant.getName());
        return metaData;
    }

    private EntityActionEventProto toProto(ActionEntityEvent<?> event) {
        return EntityActionEventProto.newBuilder()
                .setTenantId(ProtoUtils.toProto(event.getTenantId()))
                .setEntityId(ProtoUtils.toProto(event.getEntityId()))
                .setAction(event.getActionType().name())
                .setEntity(event.getEntity() != null ? JacksonUtil.toString(event.getEntity()) : "")
                .build();
    }

}
