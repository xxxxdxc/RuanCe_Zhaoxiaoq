// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor.telemetry;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.SettableFuture;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.annotation.Nullable;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.Pair;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.AttributesSaveRequest;
import com.sconnect.server.common.adaptor.JsonConverter;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.EntityView;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.asset.AssetProfile;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DashboardId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityViewId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.kv.KvEntry;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.msg.rule.engine.DeviceAttributesEventNotificationMsg;
import com.sconnect.server.common.transport.util.JsonUtils;
import com.sconnect.server.dao.model.ModelConstants;
import com.sconnect.server.gen.edge.v1.AttributeDeleteMsg;
import com.sconnect.server.gen.edge.v1.EntityDataProto;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;
import com.sconnect.server.service.profile.ScAssetProfileCache;
import com.sconnect.server.service.profile.ScDeviceProfileCache;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
public abstract class BaseTelemetryProcessor extends BaseEdgeProcessor {

    @Autowired
    private PartitionService partitionService;

    @Autowired
    private TelemetrySubscriptionService tsSubService;

    @Autowired
    private ScDeviceProfileCache deviceProfileCache;

    @Autowired
    private ScAssetProfileCache assetProfileCache;

    @Lazy
    @Autowired
    private ScQueueProducerProvider producerProvider;

    private final Gson gson = new Gson();

    private ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCoreMsg>> scCoreMsgProducer;

    @PostConstruct
    public void init() {
        scCoreMsgProducer = producerProvider.getScCoreMsgProducer();
    }

    abstract protected String getMsgSourceKey();

    public List<ListenableFuture<Void>> processTelemetryMsg(TenantId tenantId, EntityDataProto entityData) throws Exception {
        log.trace("[{}] processTelemetryMsg [{}]", tenantId, entityData);
        List<ListenableFuture<Void>> result = new ArrayList<>();
        EntityId entityId = constructEntityId(entityData.getEntityType(), entityData.getEntityIdMSB(), entityData.getEntityIdLSB());
        if (entityId != null && isEntityExists(tenantId, entityId)) {
            if ((entityData.hasPostAttributesMsg() || entityData.hasPostTelemetryMsg() || entityData.hasAttributesUpdatedMsg())) {
                Pair<ScMsgMetaData, CustomerId> pair = getBaseMsgMetadataAndCustomerId(tenantId, entityId);
                ScMsgMetaData metaData = pair.getKey();
                CustomerId customerId = pair.getValue();
                metaData.putValue(DataConstants.MSG_SOURCE_KEY, getMsgSourceKey());
                if (entityData.hasPostAttributesMsg()) {
                    metaData.putValue(DataConstants.SCOPE, entityData.getPostAttributeScope());
                    long ts = entityData.hasAttributeTs() ? entityData.getAttributeTs() : System.currentTimeMillis();
                    result.add(processPostAttributes(tenantId, customerId, entityId, entityData.getPostAttributesMsg(), metaData, ts));
                }
                if (entityData.hasAttributesUpdatedMsg()) {
                    metaData.putValue(DataConstants.SCOPE, entityData.getPostAttributeScope());
                    long ts = entityData.hasAttributeTs() ? entityData.getAttributeTs() : System.currentTimeMillis();
                    result.add(processAttributesUpdate(tenantId, customerId, entityId, entityData.getAttributesUpdatedMsg(), metaData, ts));
                }
                if (entityData.hasPostTelemetryMsg()) {
                    result.add(processPostTelemetry(tenantId, customerId, entityId, entityData.getPostTelemetryMsg(), metaData));
                }
                if (EntityType.DEVICE.equals(entityId.getEntityType())) {
                    DeviceId deviceId = new DeviceId(entityId.getId());

                    long currentTs = System.currentTimeMillis();

                    TransportProtos.DeviceActivityProto deviceActivityMsg = TransportProtos.DeviceActivityProto.newBuilder()
                            .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                            .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                            .setDeviceIdMSB(deviceId.getId().getMostSignificantBits())
                            .setDeviceIdLSB(deviceId.getId().getLeastSignificantBits())
                            .setLastActivityTime(currentTs).build();

                    log.trace("[{}][{}] device activity time is going to be updated, ts {}", tenantId, deviceId, currentTs);

                    TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, tenantId, deviceId);
                    scCoreMsgProducer.send(tpi, new ScProtoQueueMsg<>(deviceId.getId(),
                            TransportProtos.ToCoreMsg.newBuilder().setDeviceActivityMsg(deviceActivityMsg).build()), null);
                }
            }
            if (entityData.hasAttributeDeleteMsg()) {
                result.add(processAttributeDeleteMsg(tenantId, entityId, entityData.getAttributeDeleteMsg(), entityData.getEntityType()));
            }
        } else {
            log.warn("[{}] Skipping telemetry update msg because entity doesn't exists on edge, {}", tenantId, entityData);
        }
        return result;
    }

    private Pair<ScMsgMetaData, CustomerId> getBaseMsgMetadataAndCustomerId(TenantId tenantId, EntityId entityId) {
        ScMsgMetaData metaData = new ScMsgMetaData();
        CustomerId customerId = null;
        switch (entityId.getEntityType()) {
            case DEVICE -> {
                Device device = edgeCtx.getDeviceService().findDeviceById(tenantId, new DeviceId(entityId.getId()));
                if (device != null) {
                    customerId = device.getCustomerId();
                    metaData.putValue("deviceName", device.getName());
                    metaData.putValue("deviceType", device.getType());
                }
            }
            case ASSET -> {
                Asset asset = edgeCtx.getAssetService().findAssetById(tenantId, new AssetId(entityId.getId()));
                if (asset != null) {
                    customerId = asset.getCustomerId();
                    metaData.putValue("assetName", asset.getName());
                    metaData.putValue("assetType", asset.getType());
                }
            }
            case ENTITY_VIEW -> {
                EntityView entityView = edgeCtx.getEntityViewService().findEntityViewById(tenantId, new EntityViewId(entityId.getId()));
                if (entityView != null) {
                    customerId = entityView.getCustomerId();
                    metaData.putValue("entityViewName", entityView.getName());
                    metaData.putValue("entityViewType", entityView.getType());
                }
            }
            case EDGE -> {
                Edge edge = edgeCtx.getEdgeService().findEdgeById(tenantId, new EdgeId(entityId.getId()));
                if (edge != null) {
                    customerId = edge.getCustomerId();
                    metaData.putValue("edgeName", edge.getName());
                    metaData.putValue("edgeType", edge.getType());
                }
            }
            case ENTITY_GROUP -> {
                EntityGroup entityGroup = edgeCtx.getEntityGroupService().findEntityGroupById(tenantId, new EntityGroupId(entityId.getId()));
                if (entityGroup != null) {
                    metaData.putValue("entityGroupName", entityGroup.getName());
                    metaData.putValue("entityGroupType", entityGroup.getType().name());
                }
            }
            default -> log.debug("[{}] Using empty metadata for entityId [{}]", tenantId, entityId);
        }
        return new ImmutablePair<>(metaData, customerId != null ? customerId : new CustomerId(ModelConstants.NULL_UUID));
    }

    private ListenableFuture<Void> processPostTelemetry(TenantId tenantId, CustomerId customerId, EntityId entityId, TransportProtos.PostTelemetryMsg msg, ScMsgMetaData metaData) {
        SettableFuture<Void> futureToSet = SettableFuture.create();
        for (TransportProtos.TsKvListProto tsKv : msg.getTsKvListList()) {
            JsonObject json = JsonUtils.getJsonObject(tsKv.getKvList());
            metaData.putValue("ts", tsKv.getTs() + "");
            var defaultQueueAndRuleChain = getDefaultQueueNameAndRuleChainId(tenantId, entityId);
            ScMsg scMsg = ScMsg.newMsg()
                    .queueName(defaultQueueAndRuleChain.getKey())
                    .type(ScMsgType.POST_TELEMETRY_REQUEST)
                    .originator(entityId)
                    .customerId(customerId)
                    .copyMetaData(metaData)
                    .data(gson.toJson(json))
                    .ruleChainId(defaultQueueAndRuleChain.getValue())
                    .build();
            edgeCtx.getClusterService().pushMsgToRuleEngine(tenantId, scMsg.getOriginator(), scMsg, new ScQueueCallback() {
                @Override
                public void onSuccess(ScQueueMsgMetadata metadata) {
                    futureToSet.set(null);
                }

                @Override
                public void onFailure(Throwable t) {
                    log.error("[{}] Can't process post telemetry [{}]", tenantId, msg, t);
                    futureToSet.setException(t);
                }
            });
        }
        return futureToSet;
    }

    private Pair<String, RuleChainId> getDefaultQueueNameAndRuleChainId(TenantId tenantId, EntityId entityId) {
        RuleChainId ruleChainId = null;
        String queueName = null;
        if (EntityType.DEVICE.equals(entityId.getEntityType())) {
            DeviceProfile deviceProfile = deviceProfileCache.get(tenantId, new DeviceId(entityId.getId()));
            if (deviceProfile == null) {
                log.warn("[{}][{}] Device profile is null!", tenantId, entityId);
            } else {
                ruleChainId = deviceProfile.getDefaultRuleChainId();
                queueName = deviceProfile.getDefaultQueueName();
            }
        } else if (EntityType.ASSET.equals(entityId.getEntityType())) {
            AssetProfile assetProfile = assetProfileCache.get(tenantId, new AssetId(entityId.getId()));
            if (assetProfile == null) {
                log.warn("[{}][{}] Asset profile is null!", tenantId, entityId);
            } else {
                ruleChainId = assetProfile.getDefaultRuleChainId();
                queueName = assetProfile.getDefaultQueueName();
            }
        }
        return new ImmutablePair<>(queueName, ruleChainId);
    }

    private ListenableFuture<Void> processPostAttributes(TenantId tenantId, CustomerId customerId, EntityId entityId,
                                                         TransportProtos.PostAttributeMsg msg, ScMsgMetaData metaData, long ts) throws Exception {
        SettableFuture<Void> futureToSet = SettableFuture.create();
        JsonObject json = JsonUtils.getJsonObject(msg.getKvList());
        AttributeScope scope = AttributeScope.valueOf(metaData.getValue(DataConstants.SCOPE));
        List<AttributeKvEntry> attributes = JsonConverter.convertToAttributes(json, ts);
        ListenableFuture<List<AttributeKvEntry>> future = filterAttributesByTs(tenantId, entityId, scope, attributes);
        Futures.addCallback(future, new FutureCallback<>() {
            @Override
            public void onSuccess(List<AttributeKvEntry> attributesToSave) {
                JsonObject jsonToSave = filterAttributesFromJson(json, attributesToSave);
                var defaultQueueAndRuleChain = getDefaultQueueNameAndRuleChainId(tenantId, entityId);
                ScMsg scMsg = ScMsg.newMsg()
                        .queueName(defaultQueueAndRuleChain.getKey())
                        .type(ScMsgType.POST_ATTRIBUTES_REQUEST)
                        .originator(entityId)
                        .customerId(customerId)
                        .copyMetaData(metaData)
                        .data(gson.toJson(jsonToSave))
                        .ruleChainId(defaultQueueAndRuleChain.getValue())
                        .build();
                edgeCtx.getClusterService().pushMsgToRuleEngine(tenantId, scMsg.getOriginator(), scMsg, new ScQueueCallback() {
                    @Override
                    public void onSuccess(ScQueueMsgMetadata metadata) {
                        futureToSet.set(null);
                    }

                    @Override
                    public void onFailure(Throwable t) {
                        log.error("[{}] Can't process post attributes [{}]", tenantId, msg, t);
                        futureToSet.setException(t);
                    }
                });
            }

            @Override
            public void onFailure(Throwable t) {
                log.error("[{}] Can't process post attributes [{}]", tenantId, msg, t);
                futureToSet.setException(t);
            }
        }, dbCallbackExecutorService);
        return futureToSet;
    }

    private ListenableFuture<Void> processAttributesUpdate(TenantId tenantId,
                                                           CustomerId customerId,
                                                           EntityId entityId,
                                                           TransportProtos.PostAttributeMsg msg,
                                                           ScMsgMetaData metaData,
                                                           long ts) {
        SettableFuture<Void> futureToSet = SettableFuture.create();
        JsonObject json = JsonUtils.getJsonObject(msg.getKvList());
        AttributeScope scope = AttributeScope.valueOf(metaData.getValue(DataConstants.SCOPE));
        List<AttributeKvEntry> attributes = JsonConverter.convertToAttributes(json, ts);
        ListenableFuture<List<AttributeKvEntry>> future = filterAttributesByTs(tenantId, entityId, scope, attributes);
        Futures.addCallback(future, new FutureCallback<>() {
            @Override
            public void onSuccess(List<AttributeKvEntry> attributesToSave) {
                JsonObject jsonToSave = filterAttributesFromJson(json, attributesToSave);
                tsSubService.saveAttributes(AttributesSaveRequest.builder()
                        .tenantId(tenantId)
                        .entityId(entityId)
                        .scope(scope)
                        .entries(attributesToSave)
                        .callback(new FutureCallback<>() {
                            @Override
                            public void onSuccess(@Nullable Void tmp) {
                                var defaultQueueAndRuleChain = getDefaultQueueNameAndRuleChainId(tenantId, entityId);
                                ScMsg scMsg = ScMsg.newMsg()
                                        .queueName(defaultQueueAndRuleChain.getKey())
                                        .type(ScMsgType.ATTRIBUTES_UPDATED)
                                        .originator(entityId)
                                        .customerId(customerId)
                                        .copyMetaData(metaData)
                                        .data(gson.toJson(jsonToSave))
                                        .ruleChainId(defaultQueueAndRuleChain.getValue())
                                        .build();
                                edgeCtx.getClusterService().pushMsgToRuleEngine(tenantId, scMsg.getOriginator(), scMsg, new ScQueueCallback() {
                                    @Override
                                    public void onSuccess(ScQueueMsgMetadata metadata) {
                                        futureToSet.set(null);
                                    }

                                    @Override
                                    public void onFailure(Throwable t) {
                                        log.error("[{}] Can't process attributes update [{}]", tenantId, msg, t);
                                        futureToSet.setException(t);
                                    }
                                });
                            }

                            @Override
                            public void onFailure(Throwable t) {
                                log.error("[{}] Can't process attributes update [{}]", tenantId, msg, t);
                                futureToSet.setException(t);
                            }
                        })
                        .build());
            }

            @Override
            public void onFailure(Throwable t) {
                log.error("[{}] Can't process attributes update [{}]", tenantId, msg, t);
                futureToSet.setException(t);
            }
        }, dbCallbackExecutorService);
        return futureToSet;
    }

    private JsonObject filterAttributesFromJson(JsonObject json, List<AttributeKvEntry> attributesToSave) {
        Set<String> keysToSave = attributesToSave.stream()
                .map(KvEntry::getKey)
                .collect(Collectors.toSet());
        json.keySet().removeIf(key -> !keysToSave.contains(key));
        return json;
    }

    private ListenableFuture<Void> processAttributeDeleteMsg(TenantId tenantId, EntityId entityId, AttributeDeleteMsg attributeDeleteMsg, String entityType) {
        String scope = attributeDeleteMsg.getScope();
        List<String> attributeKeys = attributeDeleteMsg.getAttributeNamesList();
        ListenableFuture<List<String>> removeAllFuture = edgeCtx.getAttributesService().removeAll(tenantId, entityId, AttributeScope.valueOf(scope), attributeKeys);
        return Futures.transformAsync(removeAllFuture, removeAttributes -> {
            if (EntityType.DEVICE.name().equals(entityType)) {
                SettableFuture<Void> futureToSet = SettableFuture.create();
                edgeCtx.getClusterService().pushMsgToCore(DeviceAttributesEventNotificationMsg.onDelete(
                        tenantId, (DeviceId) entityId, scope, attributeKeys), new ScQueueCallback() {
                    @Override
                    public void onSuccess(ScQueueMsgMetadata metadata) {
                        futureToSet.set(null);
                    }

                    @Override
                    public void onFailure(Throwable t) {
                        log.error("[{}] Can't process attribute delete msg [{}]", tenantId, attributeDeleteMsg, t);
                        futureToSet.setException(t);
                    }
                });
                return futureToSet;
            } else {
                return Futures.immediateFuture(null);
            }
        }, dbCallbackExecutorService);
    }

    public EntityDataProto convertTelemetryEventToEntityDataProto(TenantId tenantId,
                                                                  EntityType entityType,
                                                                  UUID entityUUID,
                                                                  EdgeEventActionType actionType,
                                                                  JsonNode body) {
        EntityId entityId;
        switch (entityType) {
            case DEVICE -> entityId = new DeviceId(entityUUID);
            case ASSET -> entityId = new AssetId(entityUUID);
            case ENTITY_VIEW -> entityId = new EntityViewId(entityUUID);
            case DASHBOARD -> entityId = new DashboardId(entityUUID);
            case TENANT -> entityId = TenantId.fromUUID(entityUUID);
            case CUSTOMER -> entityId = new CustomerId(entityUUID);
            case USER -> entityId = new UserId(entityUUID);
            case EDGE -> entityId = new EdgeId(entityUUID);
            case ENTITY_GROUP -> entityId = new EntityGroupId(entityUUID);
            default -> {
                log.warn("[{}] Unsupported edge event type [{}]", tenantId, entityType);
                return null;
            }
        }
        String bodyJackson = JacksonUtil.toString(body);
        return bodyJackson == null ? null : EdgeMsgConstructorUtils.constructEntityDataMsg(tenantId, entityId, actionType, JsonParser.parseString(bodyJackson));
    }

    private ListenableFuture<List<AttributeKvEntry>> filterAttributesByTs(TenantId tenantId, EntityId entityId, AttributeScope scope,
                                                                          List<AttributeKvEntry> attributes) {
        List<String> keys = attributes.stream().map(KvEntry::getKey).toList();
        ListenableFuture<List<AttributeKvEntry>> future = edgeCtx.getAttributesService().find(tenantId, entityId, scope, keys);
        return Futures.transform(future, input -> {
            Map<String, Long> existingAttributesTs = input.stream().collect(Collectors.toMap(KvEntry::getKey, AttributeKvEntry::getLastUpdateTs));
            return attributes.stream()
                    .filter(attribute -> {
                        String key = attribute.getKey();
                        long incomingTs = attribute.getLastUpdateTs();
                        return incomingTs > existingAttributesTs.getOrDefault(key, 0L);
                    }).toList();
        }, dbCallbackExecutorService);
    }

}
