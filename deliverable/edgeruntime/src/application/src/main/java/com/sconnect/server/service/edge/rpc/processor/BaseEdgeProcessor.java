// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.CloudUtils;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.EntityView;
import com.sconnect.server.common.data.HasCustomerId;
import com.sconnect.server.common.data.HasName;
import com.sconnect.server.common.data.HasOwnerId;
import com.sconnect.server.common.data.HasVersion;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.BlobEntityId;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DashboardId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.EntityViewId;
import com.sconnect.server.common.data.id.HasId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.RoleId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.SchedulerEventId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.common.data.page.PageDataIterableByTenantIdEntityId;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.common.data.relation.RelationTypeGroup;
import com.sconnect.server.common.data.rule.RuleChain;
import com.sconnect.server.common.data.rule.RuleChainConnectionInfo;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgDataType;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.dao.cloud.CloudEventService;
import com.sconnect.server.dao.cloud.CloudSynchronizationManager;
import com.sconnect.server.dao.edge.EdgeSynchronizationManager;
import com.sconnect.server.dao.entity.EntityDaoRegistry;
import com.sconnect.server.dao.model.ModelConstants;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.service.edge.EdgeContextComponent;
import com.sconnect.server.service.executors.DbCallbackExecutorService;
import com.sconnect.server.service.security.permission.OwnersCacheService;
import com.sconnect.server.service.state.DefaultDeviceStateService;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import static com.sconnect.server.dao.edge.BaseRelatedEdgesService.RELATED_EDGES_CACHE_ITEMS;

@Slf4j
public abstract class BaseEdgeProcessor implements EdgeProcessor {

    protected static final Lock deviceCreationLock = new ReentrantLock();
    protected static final Lock assetCreationLock = new ReentrantLock();
    protected static final Lock widgetCreationLock = new ReentrantLock();
    protected static final Lock customerCreationLock = new ReentrantLock();

    @Lazy
    @Autowired
    protected EdgeContextComponent edgeCtx;

    @Autowired
    protected EntityDaoRegistry entityDaoRegistry;

    @Autowired
    protected EdgeSynchronizationManager edgeSynchronizationManager;

    @Autowired
    protected CloudSynchronizationManager cloudSynchronizationManager;

    @Autowired
    protected CloudEventService cloudEventService;

    @Autowired
    protected DbCallbackExecutorService dbCallbackExecutorService;

    // PE context
    @Autowired
    protected OwnersCacheService ownersCacheService;

    protected ListenableFuture<Void> saveEdgeEvent(TenantId tenantId, EdgeId edgeId, EdgeEventType type, EdgeEventActionType action, EntityId entityId, JsonNode body) {
        return saveEdgeEvent(tenantId, edgeId, type, action, entityId, body, null);
    }

    protected ListenableFuture<Void> saveEdgeEvent(TenantId tenantId,
                                                   EdgeId edgeId,
                                                   EdgeEventType type,
                                                   EdgeEventActionType action,
                                                   EntityId entityId,
                                                   JsonNode body,
                                                   EntityGroupId entityGroupId) {
        return saveEdgeEvent(tenantId, edgeId, type, action, entityId, body, entityGroupId, true);
    }

    protected ListenableFuture<Void> saveEdgeEvent(TenantId tenantId,
                                                   EdgeId edgeId,
                                                   EdgeEventType type,
                                                   EdgeEventActionType action,
                                                   EntityId entityId,
                                                   JsonNode body,
                                                   EntityGroupId entityGroupId,
                                                   boolean doValidate) {
        if (doValidate) {
            ListenableFuture<Optional<AttributeKvEntry>> future =
                    edgeCtx.getAttributesService().find(tenantId, edgeId, AttributeScope.SERVER_SCOPE, DefaultDeviceStateService.ACTIVITY_STATE);
            return Futures.transformAsync(future, activeOpt -> {
                if (activeOpt.isEmpty()) {
                    log.trace("Edge is not activated. Skipping event. tenantId [{}], edgeId [{}], type[{}], " +
                                    "action [{}], entityId [{}], body [{}], entityGroupId [{}]",
                            tenantId, edgeId, type, action, entityId, body, entityGroupId);
                    return Futures.immediateFuture(null);
                }
                if (activeOpt.get().getBooleanValue().isPresent() && activeOpt.get().getBooleanValue().get()) {
                    return doSaveEdgeEvent(tenantId, edgeId, type, action, entityId, body, entityGroupId);
                } else {
                    if (doSaveIfEdgeIsOffline(type, action)) {
                        return doSaveEdgeEvent(tenantId, edgeId, type, action, entityId, body, entityGroupId);
                    } else {
                        log.trace("Edge is not active at the moment. Skipping event. tenantId [{}], edgeId [{}], type[{}], " +
                                        "action [{}], entityId [{}], body [{}], entityGroupId [{}]",
                                tenantId, edgeId, type, action, entityId, body, entityGroupId);
                        return Futures.immediateFuture(null);
                    }
                }
            }, dbCallbackExecutorService);
        } else {
            return doSaveEdgeEvent(tenantId, edgeId, type, action, entityId, body, entityGroupId);
        }
    }

    private boolean doSaveIfEdgeIsOffline(EdgeEventType type, EdgeEventActionType action) {
        return switch (action) {
            case TIMESERIES_UPDATED, ALARM_ACK, ALARM_CLEAR, ALARM_ASSIGNED, ALARM_UNASSIGNED, ADDED_COMMENT,
                 UPDATED_COMMENT, DELETED -> true;
            default -> switch (type) {
                case ALARM, ALARM_COMMENT, RULE_CHAIN, RULE_CHAIN_METADATA, CUSTOMER, TENANT, TENANT_PROFILE, WIDGETS_BUNDLE, WIDGET_TYPE,
                     ADMIN_SETTINGS, OTA_PACKAGE, QUEUE, RELATION, CALCULATED_FIELD, AI_MODEL, API_KEY, NOTIFICATION_TEMPLATE, NOTIFICATION_TARGET, NOTIFICATION_RULE,
                     ROLE, INTEGRATION, CONVERTER, WHITE_LABELING, LOGIN_WHITE_LABELING, CUSTOM_TRANSLATION, CUSTOM_MENU, MAIL_TEMPLATES, SECRET -> true;
                default -> false;
            };
        };
    }

    private ListenableFuture<Void> doSaveEdgeEvent(TenantId tenantId, EdgeId edgeId, EdgeEventType type, EdgeEventActionType action, EntityId entityId, JsonNode body,
                                                   EntityGroupId entityGroupId) {
        log.debug("Pushing event to edge queue. tenantId [{}], edgeId [{}], type[{}], " +
                        "action [{}], entityId [{}], body [{}], entityGroupId [{}]",
                tenantId, edgeId, type, action, entityId, body, entityGroupId);

        EdgeEvent edgeEvent = EdgeUtils.constructEdgeEvent(tenantId, edgeId, type, action, entityId, body, entityGroupId);
        return edgeCtx.getEdgeEventService().saveAsync(edgeEvent);
    }

    protected ListenableFuture<Void> processActionForAllEdges(TenantId tenantId, EdgeEventType type,
                                                              EdgeEventActionType actionType, EntityId entityId,
                                                              JsonNode body, EdgeId sourceEdgeId) {
        List<ListenableFuture<Void>> futures = new ArrayList<>();
        if (TenantId.SYS_TENANT_ID.equals(tenantId)) {
            PageDataIterable<Edge> edges = new PageDataIterable<>(link -> edgeCtx.getEdgeService().findActiveEdges(link), 1024);
            for (Edge edge : edges) {
                futures.add(saveEdgeEvent(edge.getTenantId(), edge.getId(), type, actionType, entityId, body, null, false));
            }
        } else {
            futures = processActionForAllEdgesByTenantId(tenantId, type, actionType, entityId, body, sourceEdgeId, null);
        }
        return Futures.transform(Futures.allAsList(futures), voids -> null, dbCallbackExecutorService);
    }

    protected List<ListenableFuture<Void>> processActionForAllEdgesByTenantId(TenantId tenantId,
                                                                              EdgeEventType type,
                                                                              EdgeEventActionType actionType,
                                                                              EntityId entityId,
                                                                              JsonNode body,
                                                                              EdgeId sourceEdgeId,
                                                                              EntityGroupId entityGroupId) {
        List<ListenableFuture<Void>> futures = new ArrayList<>();
        PageDataIterable<Edge> edges = new PageDataIterable<>(link -> edgeCtx.getEdgeService().findEdgesByTenantId(tenantId, link), 1024);
        for (Edge edge : edges) {
            if (!edge.getId().equals(sourceEdgeId)) {
                futures.add(saveEdgeEvent(tenantId, edge.getId(), type, actionType, entityId, body, entityGroupId));
            }
        }
        return futures;
    }

    protected ListenableFuture<Void> handleUnsupportedMsgType(UpdateMsgType msgType) {
        String errMsg = String.format("Unsupported msg type %s", msgType);
        log.error(errMsg);
        return Futures.immediateFailedFuture(new RuntimeException(errMsg));
    }

    protected UpdateMsgType getUpdateMsgType(EdgeEventActionType actionType) {
        return switch (actionType) {
            case UPDATED, CREDENTIALS_UPDATED, UPDATED_COMMENT -> UpdateMsgType.ENTITY_UPDATED_RPC_MESSAGE;
            case ADDED, ADDED_TO_ENTITY_GROUP, ASSIGNED_TO_EDGE, RELATION_ADD_OR_UPDATE, ADDED_COMMENT -> UpdateMsgType.ENTITY_CREATED_RPC_MESSAGE;
            case DELETED, UNASSIGNED_FROM_EDGE, RELATION_DELETED, REMOVED_FROM_ENTITY_GROUP, CHANGE_OWNER, DELETED_COMMENT, ALARM_DELETE ->
                    UpdateMsgType.ENTITY_DELETED_RPC_MESSAGE;
            case ALARM_ACK -> UpdateMsgType.ALARM_ACK_RPC_MESSAGE;
            case ALARM_CLEAR -> UpdateMsgType.ALARM_CLEAR_RPC_MESSAGE;
            default -> throw new RuntimeException("Unsupported actionType [" + actionType + "]");
        };
    }

    @Override
    public ListenableFuture<Void> processEntityNotification(TenantId tenantId, TransportProtos.EdgeNotificationMsgProto edgeNotificationMsg) {
        EdgeEventType type = EdgeEventType.valueOf(edgeNotificationMsg.getType());
        EdgeEventActionType actionType = EdgeEventActionType.valueOf(edgeNotificationMsg.getAction());
        EntityId entityId = EntityIdFactory.getByEdgeEventTypeAndUuid(type, new UUID(edgeNotificationMsg.getEntityIdMSB(), edgeNotificationMsg.getEntityIdLSB()));
        EdgeId originatorEdgeId = safeGetEdgeId(edgeNotificationMsg.getOriginatorEdgeIdMSB(), edgeNotificationMsg.getOriginatorEdgeIdLSB());
        if (type.isAllEdgesRelated()) {
            return processEntityNotificationForAllEdges(tenantId, type, actionType, entityId, originatorEdgeId);
        } else {
            JsonNode body = JacksonUtil.toJsonNode(edgeNotificationMsg.getBody());
            EdgeId edgeId = safeGetEdgeId(edgeNotificationMsg.getEdgeIdMSB(), edgeNotificationMsg.getEdgeIdLSB());
            EntityGroupId entityGroupId = constructEntityGroupId(tenantId, edgeNotificationMsg);
            switch (actionType) {
                case UPDATED:
                case CREDENTIALS_UPDATED:
                case ADDED_TO_ENTITY_GROUP:
                    if (edgeId != null && !edgeId.equals(originatorEdgeId)) {
                        return saveEdgeEvent(tenantId, edgeId, type, actionType, entityId, body, entityGroupId);
                    } else {
                        return pushNotificationToAllRelatedEdges(tenantId, entityId, entityId, type, actionType, body, entityGroupId, originatorEdgeId);
                    }
                case DELETED:
                case REMOVED_FROM_ENTITY_GROUP:
                    if (edgeId != null) {
                        return saveEdgeEvent(tenantId, edgeId, type, actionType, entityId, body, entityGroupId);
                    } else {
                        return Futures.transform(Futures.allAsList(processActionForAllEdgesByTenantId(tenantId, type, actionType, entityId, body, originatorEdgeId, entityGroupId)),
                                voids -> null, dbCallbackExecutorService);
                    }
                case ASSIGNED_TO_EDGE:
                case UNASSIGNED_FROM_EDGE:
                    if (originatorEdgeId == null) {
                        ListenableFuture<Void> future = saveEdgeEvent(tenantId, edgeId, type, actionType, entityId, body);
                        return Futures.transformAsync(future, unused -> {
                            if (type.equals(EdgeEventType.RULE_CHAIN)) {
                                return updateDependentRuleChains(tenantId, new RuleChainId(entityId.getId()), edgeId);
                            } else {
                                return Futures.immediateFuture(null);
                            }
                        }, dbCallbackExecutorService);
                    } else {
                        return Futures.immediateFuture(null);
                    }
                case CHANGE_OWNER:
                    if (edgeId != null) {
                        return saveEdgeEvent(tenantId, edgeId, type, actionType, entityId, body);
                    } else {
                        // TODO: Edge-only:  provide logic for customer
                        return Futures.transform(Futures.allAsList(processActionForAllEdgesByTenantId(
                                tenantId, type, actionType, entityId, body, originatorEdgeId, null)), voids -> null, dbCallbackExecutorService);
                    }
                default:
                    return Futures.immediateFuture(null);
            }
        }
    }

    protected EdgeId safeGetEdgeId(long edgeIdMSB, long edgeIdLSB) {
        if (edgeIdMSB != 0 && edgeIdLSB != 0) {
            return new EdgeId(new UUID(edgeIdMSB, edgeIdLSB));
        } else {
            return null;
        }
    }

    private EntityGroupId constructEntityGroupId(TenantId tenantId, TransportProtos.EdgeNotificationMsgProto edgeNotificationMsg) {
        if (edgeNotificationMsg.getEntityGroupIdMSB() != 0 && edgeNotificationMsg.getEntityGroupIdLSB() != 0) {
            EntityGroupId entityGroupId = new EntityGroupId(new UUID(edgeNotificationMsg.getEntityGroupIdMSB(), edgeNotificationMsg.getEntityGroupIdLSB()));
            EntityGroup entityGroup = edgeCtx.getEntityGroupService().findEntityGroupById(tenantId, entityGroupId);
            if (entityGroup == null) {
                return null;
            }
            if (entityGroup.isEdgeGroupAll()) {
                return null;
            } else {
                return entityGroupId;
            }
        } else {
            return null;
        }
    }

    protected ListenableFuture<Void> pushNotificationToAllRelatedEdges(TenantId tenantId, EntityId ownerEntityId, EntityId entityId, EdgeEventType type,
                                                                       EdgeEventActionType actionType, JsonNode body,
                                                                       EntityGroupId entityGroupId, EdgeId sourceEdgeId) {
        List<ListenableFuture<Void>> futures = new ArrayList<>();
        PageDataIterableByTenantIdEntityId<EdgeId> edgeIds =
                new PageDataIterableByTenantIdEntityId<>(edgeCtx.getEdgeService()::findRelatedEdgeIdsByEntityId, tenantId, ownerEntityId, RELATED_EDGES_CACHE_ITEMS);
        for (EdgeId relatedEdgeId : edgeIds) {
            if (!relatedEdgeId.equals(sourceEdgeId)) {
                futures.add(saveEdgeEvent(tenantId, relatedEdgeId, type, actionType, entityId, body, entityGroupId));
            }
        }
        return Futures.transform(Futures.allAsList(futures), voids -> null, dbCallbackExecutorService);
    }

    private ListenableFuture<Void> updateDependentRuleChains(TenantId tenantId, RuleChainId processingRuleChainId, EdgeId edgeId) {
        List<ListenableFuture<Void>> futures = new ArrayList<>();
        PageDataIterable<RuleChain> ruleChains = new PageDataIterable<>(link -> edgeCtx.getRuleChainService().findRuleChainsByTenantIdAndEdgeId(tenantId, edgeId, link), 1024);
        for (RuleChain ruleChain : ruleChains) {
            List<RuleChainConnectionInfo> connectionInfos =
                    edgeCtx.getRuleChainService().loadRuleChainMetaData(ruleChain.getTenantId(), ruleChain.getId()).getRuleChainConnections();
            if (connectionInfos != null && !connectionInfos.isEmpty()) {
                for (RuleChainConnectionInfo connectionInfo : connectionInfos) {
                    if (connectionInfo.getTargetRuleChainId().equals(processingRuleChainId)) {
                        futures.add(saveEdgeEvent(tenantId,
                                edgeId,
                                EdgeEventType.RULE_CHAIN_METADATA,
                                EdgeEventActionType.UPDATED,
                                ruleChain.getId(),
                                null));
                    }
                }
            }
        }
        return Futures.transform(Futures.allAsList(futures), voids -> null, dbCallbackExecutorService);
    }

    private ListenableFuture<Void> processEntityNotificationForAllEdges(TenantId tenantId, EdgeEventType type, EdgeEventActionType actionType, EntityId entityId, EdgeId sourceEdgeId) {
        return switch (actionType) {
            case ADDED, UPDATED, DELETED, CREDENTIALS_UPDATED -> // used by USER entity
                    processActionForAllEdges(tenantId, type, actionType, entityId, null, sourceEdgeId);
            default -> Futures.immediateFuture(null);
        };
    }

    protected EntityId constructEntityId(String entityTypeStr, long entityIdMSB, long entityIdLSB) {
        EntityType entityType = EntityType.valueOf(entityTypeStr);
        return switch (entityType) {
            case DEVICE -> new DeviceId(new UUID(entityIdMSB, entityIdLSB));
            case ASSET -> new AssetId(new UUID(entityIdMSB, entityIdLSB));
            case ENTITY_VIEW -> new EntityViewId(new UUID(entityIdMSB, entityIdLSB));
            case DASHBOARD -> new DashboardId(new UUID(entityIdMSB, entityIdLSB));
            case TENANT -> TenantId.fromUUID(new UUID(entityIdMSB, entityIdLSB));
            case CUSTOMER -> new CustomerId(new UUID(entityIdMSB, entityIdLSB));
            case USER -> new UserId(new UUID(entityIdMSB, entityIdLSB));
            case EDGE -> new EdgeId(new UUID(entityIdMSB, entityIdLSB));
            case ENTITY_GROUP -> new EntityGroupId(new UUID(entityIdMSB, entityIdLSB));
            case CONVERTER -> new ConverterId(new UUID(entityIdMSB, entityIdLSB));
            case INTEGRATION -> new IntegrationId(new UUID(entityIdMSB, entityIdLSB));
            case SCHEDULER_EVENT -> new SchedulerEventId(new UUID(entityIdMSB, entityIdLSB));
            case BLOB_ENTITY -> new BlobEntityId(new UUID(entityIdMSB, entityIdLSB));
            case ROLE -> new RoleId(new UUID(entityIdMSB, entityIdLSB));
            default -> {
                log.warn("Unsupported entity type [{}] during construct of entity id. entityIdMSB [{}], entityIdLSB [{}]",
                        entityTypeStr, entityIdMSB, entityIdLSB);
                yield null;
            }
        };
    }

    protected UUID safeGetUUID(long mSB, long lSB) {
        return mSB != 0 && lSB != 0 ? new UUID(mSB, lSB) : null;
    }

    protected CustomerId safeGetCustomerId(long mSB, long lSB) {
        CustomerId customerId = null;
        UUID customerUUID = safeGetUUID(mSB, lSB);
        if (customerUUID != null) {
            customerId = new CustomerId(customerUUID);
        }
        return customerId;
    }

    protected boolean isEntityExists(TenantId tenantId, EntityId entityId) {
        return entityDaoRegistry.getDao(entityId.getEntityType()).existsById(tenantId, entityId.getId());
    }

    protected ListenableFuture<Void> requestForCalculatedFieldData(TenantId tenantId, EntityId entityId) {
        List<ListenableFuture<Void>> futures = new ArrayList<>();
        CloudEventType cloudEventType = CloudUtils.getCloudEventTypeByEntityType(entityId.getEntityType());
        log.info("Adding CALCULATED_FIELD_REQUEST {} {}", entityId, cloudEventType);
        futures.add(cloudEventService.saveCloudEventAsync(tenantId, cloudEventType,
                EdgeEventActionType.CALCULATED_FIELD_REQUEST, entityId, null, null));

        return Futures.transform(Futures.allAsList(futures), voids -> null, dbCallbackExecutorService);
    }

    protected ListenableFuture<Void> requestForAdditionalData(TenantId tenantId, EntityId entityId) {
        List<ListenableFuture<Void>> futures = new ArrayList<>();
        CloudEventType cloudEventType = CloudUtils.getCloudEventTypeByEntityType(entityId.getEntityType());
        log.info("Adding ATTRIBUTES_REQUEST/RELATION_REQUEST {} {}", entityId, cloudEventType);
        futures.add(cloudEventService.saveCloudEventAsync(tenantId, cloudEventType,
                EdgeEventActionType.ATTRIBUTES_REQUEST, entityId, null, null));
        futures.add(cloudEventService.saveCloudEventAsync(tenantId, cloudEventType,
                EdgeEventActionType.RELATION_REQUEST, entityId, null, null));
        return Futures.transform(Futures.allAsList(futures), voids -> null, dbCallbackExecutorService);
    }

    protected void createRelationFromEdge(TenantId tenantId, EdgeId edgeId, EntityId entityId) {
        EntityRelation relation = new EntityRelation();
        relation.setFrom(edgeId);
        relation.setTo(entityId);
        relation.setTypeGroup(RelationTypeGroup.COMMON);
        relation.setType(EntityRelation.EDGE_TYPE);
        edgeCtx.getRelationService().saveRelation(tenantId, relation);
    }

    protected <T extends HasId<? extends EntityId>> void pushEntityEventToRuleEngine(TenantId tenantId, T entity, ScMsgType msgType) {
        pushEntityEventToRuleEngine(tenantId, null, entity, msgType);
    }

    protected <T extends HasId<? extends EntityId>> void pushEntityEventToRuleEngine(TenantId tenantId, Edge edge, T entity, ScMsgType msgType) {
        try {
            String entityAsString = JacksonUtil.toString(entity);
            CustomerId customerId = getCustomerId(entity);
            ScMsgMetaData scMsgMetaData = edge == null ? ScMsgMetaData.EMPTY : getEdgeActionTbMsgMetaData(edge, customerId);

            pushEntityEventToRuleEngine(tenantId, entity.getId(), customerId, msgType, entityAsString, scMsgMetaData);
        } catch (Exception e) {
            log.warn("[{}][{}] Failed to push entity action for {} to rule engine: {}", tenantId, entity.getId(), entity.getId().getEntityType(), msgType.name(), e);
        }
    }

    private <T extends HasId<? extends EntityId>> CustomerId getCustomerId(T entity) {
        if (entity instanceof HasCustomerId hasCustomer) {
            return hasCustomer.getCustomerId();
        }
        return null;
    }

    protected ScMsgMetaData getEdgeActionTbMsgMetaData(Edge edge, CustomerId customerId) {
        ScMsgMetaData metaData = new ScMsgMetaData();
        metaData.putValue("edgeId", edge.getId().toString());
        metaData.putValue("edgeName", edge.getName());
        if (customerId != null && !customerId.isNullUid()) {
            metaData.putValue("customerId", customerId.toString());
        }
        return metaData;
    }

    protected void pushEntityEventToRuleEngine(TenantId tenantId, EntityId entityId, CustomerId customerId,
                                               ScMsgType msgType, String msgData, ScMsgMetaData metaData) {
        ScMsg scMsg = ScMsg.newMsg()
                .type(msgType)
                .originator(entityId)
                .customerId(customerId)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data(msgData)
                .build();
        edgeCtx.getClusterService().pushMsgToRuleEngine(tenantId, entityId, scMsg, new ScQueueCallback() {
            @Override
            public void onSuccess(ScQueueMsgMetadata metadata) {
                log.debug("[{}] Successfully send ENTITY_CREATED EVENT to rule engine [{}]", tenantId, msgData);
            }

            @Override
            public void onFailure(Throwable t) {
                log.warn("[{}] Failed to send ENTITY_CREATED EVENT to rule engine [{}]", tenantId, msgData, t);
            }
        });
    }

    protected void changeOwnerIfRequired(TenantId tenantId, CustomerId customerId, EntityId entityId) throws SconnectException {
        EntityId newOwnerId = getOwnerId(tenantId, customerId);
        EntityId currentOwnerId;
        switch (entityId.getEntityType()) {
            case DEVICE -> {
                Device device = edgeCtx.getDeviceService().findDeviceById(tenantId, new DeviceId(entityId.getId()));
                currentOwnerId = device.getOwnerId();
                if (!newOwnerId.equals(currentOwnerId) && checkIfNewOwnerIsCustomerAndExists(tenantId, newOwnerId)) {
                    ownersCacheService.changeDeviceOwner(tenantId, newOwnerId, device);
                }
            }
            case ASSET -> {
                Asset asset = edgeCtx.getAssetService().findAssetById(tenantId, new AssetId(entityId.getId()));
                currentOwnerId = asset.getOwnerId();
                if (!newOwnerId.equals(currentOwnerId) && checkIfNewOwnerIsCustomerAndExists(tenantId, newOwnerId)) {
                    ownersCacheService.changeAssetOwner(tenantId, newOwnerId, asset);
                }
            }
            case ENTITY_VIEW -> {
                EntityView entityView = edgeCtx.getEntityViewService().findEntityViewById(tenantId, new EntityViewId(entityId.getId()));
                currentOwnerId = entityView.getOwnerId();
                if (!newOwnerId.equals(currentOwnerId) && checkIfNewOwnerIsCustomerAndExists(tenantId, newOwnerId)) {
                    ownersCacheService.changeEntityViewOwner(tenantId, newOwnerId, entityView);
                }
            }
            case USER -> {
                User user = edgeCtx.getUserService().findUserById(tenantId, new UserId(entityId.getId()));
                currentOwnerId = user.getOwnerId();
                if (!newOwnerId.equals(currentOwnerId) && checkIfNewOwnerIsCustomerAndExists(tenantId, newOwnerId)) {
                    ownersCacheService.changeUserOwner(tenantId, newOwnerId, user);
                }
            }
            case DASHBOARD -> {
                Dashboard dashboard = edgeCtx.getDashboardService().findDashboardById(tenantId, new DashboardId(entityId.getId()));
                currentOwnerId = dashboard.getOwnerId();
                if (!newOwnerId.equals(currentOwnerId) && checkIfNewOwnerIsCustomerAndExists(tenantId, newOwnerId)) {
                    ownersCacheService.changeDashboardOwner(tenantId, newOwnerId, dashboard);
                }
            }
            case CUSTOMER -> {
                Customer customer = edgeCtx.getCustomerService().findCustomerById(tenantId, new CustomerId(entityId.getId()));
                currentOwnerId = customer.getOwnerId();
                if (!newOwnerId.equals(currentOwnerId) && checkIfNewOwnerIsCustomerAndExists(tenantId, newOwnerId)) {
                    ownersCacheService.changeCustomerOwner(tenantId, newOwnerId, customer);
                }
            }
            case EDGE -> {
                Edge edge = edgeCtx.getEdgeService().findEdgeById(tenantId, new EdgeId(entityId.getId()));
                currentOwnerId = edge.getOwnerId();
                if (!newOwnerId.equals(currentOwnerId) && checkIfNewOwnerIsCustomerAndExists(tenantId, newOwnerId)) {
                    ownersCacheService.changeEdgeOwner(tenantId, newOwnerId, edge);
                }
            }
        }
    }

    private boolean checkIfNewOwnerIsCustomerAndExists(TenantId tenantId, EntityId newOwnerId) {
        if (EntityType.TENANT.equals(newOwnerId.getEntityType())) {
            return true;
        }
        if (EntityId.NULL_UUID.equals(newOwnerId.getId())) {
            return false;
        }
        Customer customerById = edgeCtx.getCustomerService().findCustomerById(tenantId, new CustomerId(newOwnerId.getId()));
        return customerById != null;
    }

    protected boolean isCustomerNotExists(TenantId tenantId, CustomerId customerId) {
        if (customerId == null || EntityId.NULL_UUID.equals(customerId.getId())) {
            return false;
        }
        Customer customerById = edgeCtx.getCustomerService().findCustomerById(tenantId, customerId);
        return customerById == null;
    }

    private EntityId getOwnerId(TenantId tenantId, CustomerId customerId) {
        return customerId != null && !customerId.isNullUid() ? customerId : tenantId;
    }

    protected void safeAddEntityToGroup(TenantId tenantId, EntityGroupId entityGroupId, EntityId entityId) {
        if (entityGroupId != null && !ModelConstants.NULL_UUID.equals(entityGroupId.getId())) {
            EntityGroup entityGroup = edgeCtx.getEntityGroupService().findEntityGroupById(tenantId, entityGroupId);
            if (entityGroup != null) {
                edgeCtx.getEntityGroupService().addEntityToEntityGroup(tenantId, entityGroupId, entityId);
            }
        }
    }

    protected ListenableFuture<Void> removeEntityIfInSingleAllGroup(TenantId tenantId, EntityId entityId, Runnable provider) {
        try {
            List<EntityGroupId> list =
                    edgeCtx.getEntityGroupService().findEntityGroupsForEntityAsync(tenantId, entityId).get();
            if (list.size() == 1) {
                provider.run();
            }
        } catch (Exception e) {
            log.error("Failed to remove entity from group", e);
        }
        return Futures.immediateFuture(null);
    }

    protected boolean isSaveRequired(HasVersion current, HasVersion updated) {
        if (current != null) {
            current.setVersion(null);
        }
        updated.setVersion(null);
        return !updated.equals(current);
    }

    protected <I extends EntityId, E extends HasName & HasId<I>> Optional<String> generateUniqueNameIfDuplicateExists(
            TenantId tenantId, I entityId, E entity, @Nullable E entityWithSameName) {

        if (entityWithSameName == null || entityWithSameName.getId().equals(entityId)) {
            return Optional.empty();
        }
        String currentName = entity.getName();
        String newEntityName = generateRandomAlphabeticString(currentName);

        log.warn("[{}] Entity with name '{}' already exists (id={}). Renaming to '{}'", tenantId, currentName, entityWithSameName.getId(), newEntityName);
        return Optional.of(newEntityName);
    }

    protected static String generateRandomAlphabeticString(String prefix) {
        return prefix + "_" + StringUtils.randomAlphabetic(15);
    }

    protected <T extends HasOwnerId & HasId<? extends EntityId>> void addEntityToEdgeAllGroup(TenantId tenantId, Edge edge, T entity) {
        if (entity == null) {
            return;
        }
        EntityId entityId = entity.getId();
        EntityType entityType = entityId.getEntityType();
        try {
            EntityType ownerType = entity.getOwnerId().getEntityType();
            EntityGroup edgeEntityGroup = edgeCtx.getEntityGroupService().findOrCreateEdgeAllGroupAsync(tenantId, edge, edge.getName(), ownerType, entityType).get();
            if (edgeEntityGroup != null) {
                edgeCtx.getEntityGroupService().addEntityToEntityGroup(tenantId, edgeEntityGroup.getId(), entityId);
            }
        } catch (Exception e) {
            log.warn("[{}] Can't add entity to edge {} 'All' group, entity id [{}]", tenantId, entityType, entityId, e);
            throw new RuntimeException(e);
        }
    }

    protected <T extends HasOwnerId & HasId<? extends EntityId>> void removeEntityFromEdgeAllGroup(TenantId tenantId, Edge edge, T entity) {
        if (entity == null) {
            return;
        }
        EntityId entityId = entity.getId();
        EntityType entityType = entityId.getEntityType();
        try {
            EntityType ownerType = entity.getOwnerId().getEntityType();
            EntityGroup edgeEntityGroup = edgeCtx.getEntityGroupService().findOrCreateEdgeAllGroupAsync(tenantId, edge, edge.getName(), ownerType, entityType).get();
            if (edgeEntityGroup != null) {
                edgeCtx.getEntityGroupService().removeEntityFromEntityGroup(tenantId, edgeEntityGroup.getId(), entityId);
            }
        } catch (Exception e) {
            log.warn("[{}] Can't delete entity from edge {} 'All' group, entity id [{}]", tenantId, entityType, entityId, e);
            throw new RuntimeException(e);
        }
    }

}
