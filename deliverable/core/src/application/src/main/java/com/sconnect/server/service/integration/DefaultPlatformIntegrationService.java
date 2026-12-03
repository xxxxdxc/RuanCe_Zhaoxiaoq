// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.DonAsynchron;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.rule.engine.api.TimeseriesSaveRequest;
import com.sconnect.server.common.data.ApiUsageRecordKey;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.EntityView;
import com.sconnect.server.common.data.JavaSerDesUtil;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.asset.AssetProfile;
import com.sconnect.server.common.data.event.Event;
import com.sconnect.server.common.data.event.EventType;
import com.sconnect.server.common.data.event.LifecycleEvent;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.AssetProfileId;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.DeviceProfileId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.AbstractIntegration;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.kv.BaseAttributeKvEntry;
import com.sconnect.server.common.data.kv.JsonDataEntry;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.objects.TelemetryEntityView;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.common.data.relation.RelationTypeGroup;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.stats.ScApiUsageReportClient;
import com.sconnect.server.common.transport.util.JsonUtils;
import com.sconnect.server.common.util.KvProtoUtil;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.dao.asset.AssetService;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.dao.device.DeviceService;
import com.sconnect.server.dao.entityview.EntityViewService;
import com.sconnect.server.dao.event.EventService;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.relation.RelationService;
import com.sconnect.server.exception.SconnectRuntimeException;
import com.sconnect.server.gen.integration.AssetUplinkDataProto;
import com.sconnect.server.gen.integration.DeviceUplinkDataProto;
import com.sconnect.server.gen.integration.EntityViewDataProto;
import com.sconnect.server.gen.integration.ScIntegrationEventProto;
import com.sconnect.server.gen.integration.ScIntegrationTsDataProto;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.DeviceActivityProto;
import com.sconnect.server.gen.transport.TransportProtos.PostAttributeMsg;
import com.sconnect.server.gen.transport.TransportProtos.PostTelemetryMsg;
import com.sconnect.server.gen.transport.TransportProtos.SessionInfoProto;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.ScRuleEngineProducerService;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.executors.DbCallbackExecutorService;
import com.sconnect.server.service.profile.DefaultScAssetProfileCache;
import com.sconnect.server.service.profile.DefaultScDeviceProfileCache;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Service
@ScCoreComponent
public class DefaultPlatformIntegrationService extends IntegrationActivityManager implements PlatformIntegrationService {

    private final ConcurrentMap<TenantId, RefCountedLock> entityCreationLocks = new ConcurrentHashMap<>();

    @Autowired
    private EventService eventService;

    @Autowired
    @Lazy
    private ScQueueProducerProvider producerProvider;

    @Autowired
    private ScRuleEngineProducerService ruleEngineProducerService;

    @Autowired
    private TelemetrySubscriptionService telemetrySubscriptionService;

    @Autowired
    private AttributesService attributesService;

    @Autowired
    private DeviceService deviceService;

    @Autowired
    private AssetService assetService;

    @Autowired
    private EntityViewService entityViewService;

    @Autowired
    private CustomerService customerService;

    @Autowired
    private RelationService relationService;

    @Autowired
    private EntityGroupService entityGroupService;

    @Autowired
    private DbCallbackExecutorService callbackExecutorService;

    @Autowired
    private ScApiUsageReportClient apiUsageReportClient;

    @Autowired
    private DefaultScDeviceProfileCache deviceProfileCache;

    @Autowired
    private DefaultScAssetProfileCache assetProfileCache;

    private ExecutorService callbackExecutor;

    private final Gson gson = new Gson();

    protected ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToRuleEngineMsg>> integrationRuleEngineMsgProducer;

    @PostConstruct
    public void init() {
        super.init();
        integrationRuleEngineMsgProducer = producerProvider.getIntegrationRuleEngineMsgProducer();
        this.callbackExecutor = SconnectExecutors.newWorkStealingPool(20, "default-integration-callback");
    }

    @PreDestroy
    public void destroy() {
        if (callbackExecutor != null) {
            callbackExecutor.shutdownNow();
        }
    }

    @Override
    public Runnable processUplinkData(AbstractIntegration integration, DeviceUplinkDataProto data, IntegrationCallback<Void> callback) {
        return processUplinkData(integration, integration.getId().getId(), data, callback); //for local integration context sessionId is exact integrationId
    }

    @Override
    public Runnable processUplinkData(AbstractIntegration integration, UUID sessionId, DeviceUplinkDataProto data, IntegrationCallback<Void> callback) {
        Device device = processGetOrCreateDevice(integration, data.getDeviceName(), data.getDeviceType(), data.getDeviceLabel(), data.getCustomerName(), data.getGroupName());
        TransportProtos.SessionInfoProto sessionInfo = ProtoUtils.toSessionInfo(sessionId, device);

        return () -> {
            boolean hasTelemetry = data.hasPostTelemetryMsg();
            boolean hasAttributes = data.hasPostAttributesMsg();

            if (!hasTelemetry && !hasAttributes) {
                callback.onSuccess(null);
                return;
            }

            int operationCount = (hasTelemetry ? 1 : 0) + (hasAttributes ? 1 : 0);
            IntegrationCallback<Void> compositeCallback = operationCount > 1 ? new CompositeCallback(operationCount, callback) : callback;

            if (hasTelemetry) {
                process(sessionInfo, data.getPostTelemetryMsg(), compositeCallback);
            }

            if (hasAttributes) {
                process(sessionInfo, data.getPostAttributesMsg(), compositeCallback);
            }
        };
    }

    @Override
    public Runnable processUplinkData(AbstractIntegration configuration, AssetUplinkDataProto data, IntegrationCallback<Void> callback) {
        Asset asset = processGetOrCreateAsset(configuration, data.getAssetName(), data.getAssetType(), data.getAssetLabel(), data.getCustomerName(), data.getGroupName());

        return () -> {
            boolean hasTelemetry = data.hasPostTelemetryMsg();
            boolean hasAttributes = data.hasPostAttributesMsg();

            if (!hasTelemetry && !hasAttributes) {
                callback.onSuccess(null);
                return;
            }

            int operationCount = (hasTelemetry ? 1 : 0) + (hasAttributes ? 1 : 0);
            IntegrationCallback<Void> compositeCallback = operationCount > 1 ? new CompositeCallback(operationCount, callback) : callback;

            if (hasTelemetry) {
                process(asset, data.getPostTelemetryMsg(), compositeCallback);
            }

            if (hasAttributes) {
                process(asset, data.getPostAttributesMsg(), compositeCallback);
            }
        };
    }

    @Override
    public Runnable processUplinkData(AbstractIntegration integrationInfo, EntityViewDataProto data, IntegrationCallback<Void> callback) {
        Device device = processGetOrCreateDevice(integrationInfo, data.getDeviceName(), data.getDeviceType(), null, null, null);
        getOrCreateEntityView(integrationInfo, device, data);
        return () -> callback.onSuccess(null);
    }

    @Override
    public void processUplinkData(AbstractIntegration info, ScMsg data, IntegrationApiCallback callback) {
        process(info.getTenantId(), data, callback);
    }

    @Override
    public void processUplinkData(ScIntegrationEventProto data, IntegrationApiCallback callback) {
        TenantId tenantId = TenantId.fromUUID(new UUID(data.getTenantIdMSB(), data.getTenantIdLSB()));
        var eventSource = data.getSource();
        EntityId entityid = null;
        switch (eventSource) {
            case DEVICE:
                Device device = deviceService.findDeviceByTenantIdAndName(tenantId, data.getDeviceName());
                if (device != null) {
                    entityid = device.getId();
                }
                break;
            case INTEGRATION:
                entityid = new IntegrationId(new UUID(data.getEventSourceIdMSB(), data.getEventSourceIdLSB()));
                break;
            case UPLINK_CONVERTER:
            case DOWNLINK_CONVERTER:
                entityid = new ConverterId(new UUID(data.getEventSourceIdMSB(), data.getEventSourceIdLSB()));
                break;
        }
        if (entityid != null) {
            saveEvent(tenantId, entityid, data, callback);
        } else {
            callback.onSuccess(null);
        }
    }

    @Override
    public void processUplinkData(ScIntegrationTsDataProto data, IntegrationApiCallback integrationApiCallback) {
        TenantId tenantId = TenantId.fromUUID(new UUID(data.getTenantIdMSB(), data.getTenantIdLSB()));
        var eventSource = data.getSource();
        EntityId entityid = switch (eventSource) {
            case INTEGRATION -> new IntegrationId(new UUID(data.getEntityIdMSB(), data.getEntityIdLSB()));
            case UPLINK_CONVERTER, DOWNLINK_CONVERTER -> new ConverterId(new UUID(data.getEntityIdMSB(), data.getEntityIdLSB()));
            default -> throw new RuntimeException("Not supported!");
        };

        List<TsKvEntry> statistics = KvProtoUtil.fromTsValueProtoList(data.getTsDataList());
        telemetrySubscriptionService.saveTimeseriesInternal(TimeseriesSaveRequest.builder()
                .tenantId(tenantId)
                .entityId(entityid)
                .entries(statistics)
                .callback(new FutureCallback<>() {
                    @Override
                    public void onSuccess(Void result) {
                        log.trace("[{}] Persisted statistics telemetry: {}", entityid, statistics);
                    }

                    @Override
                    public void onFailure(Throwable t) {
                        log.warn("[{}] Failed to persist statistics telemetry: {}", entityid, statistics, t);
                    }
                })
                .build());
    }

    @Override
    public void processDeviceActivityData(DeviceActivityProto data, IntegrationApiCallback callback) {
        try {
            TenantId tenantId = TenantId.fromUUID(new UUID(data.getTenantIdMSB(), data.getTenantIdLSB()));
            DeviceId deviceId = new DeviceId(new UUID(data.getDeviceIdMSB(), data.getDeviceIdLSB()));
            onActivity(new IntegrationActivityKey(tenantId, deviceId), null, getCurrentTimeMillis());
            callback.onSuccess(null);
        } catch (Exception e) {
            callback.onError(e);
        }
    }

    private void saveEvent(TenantId tenantId, EntityId entityId, ScIntegrationEventProto proto, IntegrationApiCallback callback) {
        try {
            Event event = JavaSerDesUtil.decode(proto.getEvent().toByteArray());
            event.setTenantId(tenantId);
            event.setEntityId(entityId.getId());

            ListenableFuture<Void> saveEventFuture = eventService.saveAsync(event);

            if (entityId.getEntityType().equals(EntityType.INTEGRATION) && event.getType().equals(EventType.LC_EVENT)) {
                LifecycleEvent lcEvent = (LifecycleEvent) event;

                String key = "integration_status_" + event.getServiceId().toLowerCase();

                if (lcEvent.getLcEventType().equals("STARTED") || lcEvent.getLcEventType().equals("UPDATED")) {
                    ObjectNode value = JacksonUtil.newObjectNode();

                    if (lcEvent.isSuccess()) {
                        value.put("success", true);
                    } else {
                        value.put("success", false);
                        value.put("serviceId", lcEvent.getServiceId());
                        value.put("error", lcEvent.getError());
                    }

                    AttributeKvEntry attr = new BaseAttributeKvEntry(new JsonDataEntry(key, JacksonUtil.toString(value)), event.getCreatedTime());

                    saveEventFuture = Futures.transformAsync(saveEventFuture, _ ->
                                    Futures.transform(attributesService.save(tenantId, entityId, AttributeScope.SERVER_SCOPE, Collections.singletonList(attr)),
                                            _ -> null, MoreExecutors.directExecutor()),
                            MoreExecutors.directExecutor());
                } else if (lcEvent.getLcEventType().equals("STOPPED")) {
                    saveEventFuture = Futures.transformAsync(saveEventFuture, _ ->
                                    Futures.transform(attributesService.removeAll(tenantId, entityId, AttributeScope.SERVER_SCOPE, Collections.singletonList(key)),
                                            _ -> null, MoreExecutors.directExecutor()),
                            MoreExecutors.directExecutor());
                }
            }

            DonAsynchron.withCallback(saveEventFuture, callback::onSuccess, callback::onError);
        } catch (Exception t) {
            log.error("[{}][{}][{}] Failed to save event!", tenantId, entityId, proto.getEvent(), t);
            callback.onError(t);
            throw t;
        }
    }

    @Override
    public void process(SessionInfoProto sessionInfo, PostTelemetryMsg msg, IntegrationCallback<Void> callback) {
        try {
            if (msg.getTsKvListCount() == 0) {
                callback.onSuccess(null);
                return;
            }
            TenantId tenantId = TenantId.fromUUID(new UUID(sessionInfo.getTenantIdMSB(), sessionInfo.getTenantIdLSB()));
            DeviceId deviceId = new DeviceId(new UUID(sessionInfo.getDeviceIdMSB(), sessionInfo.getDeviceIdLSB()));
            onActivity(new IntegrationActivityKey(tenantId, deviceId), null, getCurrentTimeMillis());
            int dataPoints = 0;
            for (TransportProtos.TsKvListProto tsKv : msg.getTsKvListList()) {
                dataPoints += tsKv.getKvCount();
            }
            MsgPackCallback packCallback = new MsgPackCallback(msg.getTsKvListCount(), new ApiStatsProxyCallback<>(tenantId, getCustomerId(sessionInfo), dataPoints, callback));
            for (TransportProtos.TsKvListProto tsKv : msg.getTsKvListList()) {
                ScMsgMetaData metaData = new ScMsgMetaData();
                metaData.putValue("deviceName", sessionInfo.getDeviceName());
                metaData.putValue("deviceType", sessionInfo.getDeviceType());
                metaData.putValue("ts", tsKv.getTs() + "");
                JsonObject json = JsonUtils.getJsonObject(tsKv.getKvList());
                sendToRuleEngine(tenantId, deviceId, sessionInfo, json, metaData, ScMsgType.POST_TELEMETRY_REQUEST, packCallback);
            }
        } catch (Exception e) {
            callback.onError(e);
        }
    }

    @Override
    public void process(SessionInfoProto sessionInfo, PostAttributeMsg msg, IntegrationCallback<Void> callback) {
        try {
            TenantId tenantId = TenantId.fromUUID(new UUID(sessionInfo.getTenantIdMSB(), sessionInfo.getTenantIdLSB()));
            DeviceId deviceId = new DeviceId(new UUID(sessionInfo.getDeviceIdMSB(), sessionInfo.getDeviceIdLSB()));
            onActivity(new IntegrationActivityKey(tenantId, deviceId), null, getCurrentTimeMillis());
            JsonObject json = JsonUtils.getJsonObject(msg.getKvList());
            ScMsgMetaData metaData = new ScMsgMetaData();
            metaData.putValue("deviceName", sessionInfo.getDeviceName());
            metaData.putValue("deviceType", sessionInfo.getDeviceType());
            sendToRuleEngine(tenantId, deviceId, sessionInfo, json, metaData, ScMsgType.POST_ATTRIBUTES_REQUEST,
                    new IntegrationScQueueCallback(new ApiStatsProxyCallback<>(tenantId, getCustomerId(sessionInfo), msg.getKvList().size(), callback)));
        } catch (Exception e) {
            callback.onError(e);
        }
    }

    @Override
    public void process(TenantId tenantId, ScMsg scMsg, IntegrationCallback<Void> callback) {
        sendToRuleEngine(tenantId, scMsg, new IntegrationScQueueCallback(new ApiStatsProxyCallback<>(tenantId, scMsg.getCustomerId(), 1, callback)));
    }

    @Override
    public Device processGetOrCreateDevice(AbstractIntegration integration, String name, String type, String label, String customerName, String groupName) {
        Device device = deviceService.findDeviceByTenantIdAndName(integration.getTenantId(), name);
        if (device != null) {
            return device;
        }
        RefCountedLock ref = entityCreationLocks.compute(integration.getTenantId(), (_, v) -> {
            if (v == null) {
                v = new RefCountedLock();
            }
            v.refCount++;
            return v;
        });
        ref.lock.lock();
        try {
            device = deviceService.findDeviceByTenantIdAndName(integration.getTenantId(), name);
            if (device == null) {
                if (!integration.isAllowCreateDevicesOrAssets()) {
                    throw new SconnectRuntimeException("Creating devices is forbidden!", SconnectErrorCode.PERMISSION_DENIED);
                }
                device = new Device();
                device.setName(name);
                device.setType(type);
                device.setTenantId(integration.getTenantId());
                if (!StringUtils.isEmpty(label)) {
                    device.setLabel(label);
                }
                if (!StringUtils.isEmpty(customerName)) {
                    Customer customer = getOrCreateCustomer(integration, customerName);
                    device.setCustomerId(customer.getId());
                }

                device = deviceService.saveDevice(device);

                if (!StringUtils.isEmpty(groupName)) {
                    addEntityToEntityGroup(groupName, integration, device.getId(), device.getOwnerId(), device.getEntityType());
                }

                createRelationFromIntegration(integration, device.getId());
                pushDeviceCreatedEventToRuleEngine(integration, device);
            }
            return device;
        } finally {
            ref.lock.unlock();
            entityCreationLocks.compute(integration.getTenantId(), (_, v) -> {
                if (v == null) {
                    return null;
                }
                v.refCount--;
                return v.refCount <= 0 ? null : v;
            });
        }
    }

    @Override
    public Asset processGetOrCreateAsset(AbstractIntegration integration, String name, String type, String label, String customerName, String groupName) {
        Asset asset = assetService.findAssetByTenantIdAndName(integration.getTenantId(), name);
        if (asset != null) {
            return asset;
        }
        RefCountedLock ref = entityCreationLocks.compute(integration.getTenantId(), (k, v) -> {
            if (v == null) {
                v = new RefCountedLock();
            }
            v.refCount++;
            return v;
        });
        ref.lock.lock();
        try {
            asset = assetService.findAssetByTenantIdAndName(integration.getTenantId(), name);
            if (asset == null) {
                if (!integration.isAllowCreateDevicesOrAssets()) {
                    throw new SconnectRuntimeException("Creating assets is forbidden!", SconnectErrorCode.PERMISSION_DENIED);
                }
                asset = new Asset();
                asset.setName(name);
                asset.setType(type);
                asset.setTenantId(integration.getTenantId());
                if (!StringUtils.isEmpty(label)) {
                    asset.setLabel(label);
                }
                if (!StringUtils.isEmpty(customerName)) {
                    Customer customer = getOrCreateCustomer(integration, customerName);
                    asset.setCustomerId(customer.getId());
                }
                asset = assetService.saveAsset(asset);

                if (!StringUtils.isEmpty(groupName)) {
                    addEntityToEntityGroup(groupName, integration, asset.getId(), asset.getOwnerId(), asset.getEntityType());
                }

                createRelationFromIntegration(integration, asset.getId());
                pushAssetCreatedEventToRuleEngine(integration, asset);
            }
            return asset;
        } finally {
            ref.lock.unlock();
            entityCreationLocks.compute(integration.getTenantId(), (k, v) -> {
                if (v == null) {
                    return null;
                }
                v.refCount--;
                return v.refCount <= 0 ? null : v;
            });
        }
    }

    private EntityView getOrCreateEntityView(AbstractIntegration configuration, Device device, EntityViewDataProto proto) {
        String entityViewName = proto.getViewName();
        EntityView entityView = entityViewService.findEntityViewByTenantIdAndName(configuration.getTenantId(), entityViewName);
        if (entityView == null) {
            RefCountedLock ref = entityCreationLocks.compute(configuration.getTenantId(), (k, v) -> {
                if (v == null) {
                    v = new RefCountedLock();
                }
                v.refCount++;
                return v;
            });
            ref.lock.lock();
            try {
                entityView = entityViewService.findEntityViewByTenantIdAndName(configuration.getTenantId(), entityViewName);
                if (entityView == null) {
                    entityView = new EntityView();
                    entityView.setName(entityViewName);
                    entityView.setType(proto.getViewType());
                    entityView.setTenantId(configuration.getTenantId());
                    entityView.setEntityId(device.getId());

                    TelemetryEntityView telemetryEntityView = new TelemetryEntityView();
                    telemetryEntityView.setTimeseries(proto.getTelemetryKeysList());
                    entityView.setKeys(telemetryEntityView);

                    entityView = entityViewService.saveEntityView(entityView);
                    createRelationFromIntegration(configuration, entityView.getId());
                }
            } finally {
                ref.lock.unlock();
                entityCreationLocks.compute(configuration.getTenantId(), (k, v) -> {
                    if (v == null) {
                        return null;
                    }
                    v.refCount--;
                    return v.refCount <= 0 ? null : v;
                });
            }
        }
        return entityView;
    }

    private Customer getOrCreateCustomer(AbstractIntegration integration, String customerName) {
        Customer customer;
        Optional<Customer> customerOptional = customerService.findCustomerByTenantIdAndTitle(integration.getTenantId(), customerName);
        if (customerOptional.isPresent()) {
            customer = customerOptional.get();
        } else {
            customer = new Customer();
            customer.setTitle(customerName);
            customer.setTenantId(integration.getTenantId());
            customer = customerService.saveCustomer(customer);
            pushCustomerCreatedEventToRuleEngine(integration, customer);
        }
        return customer;
    }

    private void addEntityToEntityGroup(String groupName, AbstractIntegration integration, EntityId entityId, EntityId parentId, EntityType entityType) {
        TenantId tenantId = integration.getTenantId();
        ListenableFuture<Optional<EntityGroup>> futureEntityGroup = entityGroupService
                .findEntityGroupByTypeAndNameAsync(tenantId, parentId, entityType, groupName);

        DonAsynchron.withCallback(futureEntityGroup, optionalEntityGroup -> {
            EntityGroup entityGroup =
                    optionalEntityGroup.orElseGet(() -> createEntityGroup(groupName, parentId, entityType, tenantId));
            pushEntityGroupCreatedEventToRuleEngine(integration, entityGroup);
            entityGroupService.addEntityToEntityGroup(tenantId, entityGroup.getId(), entityId);
        }, throwable -> log.warn("[{}][{}] Failed to find entity group: {}:{}", tenantId, parentId, entityType, groupName, throwable), callbackExecutorService);
    }

    private EntityGroup createEntityGroup(String entityGroupName, EntityId parentEntityId, EntityType entityType, TenantId tenantId) {
        EntityGroup entityGroup = new EntityGroup();
        entityGroup.setName(entityGroupName);
        entityGroup.setType(entityType);
        return entityGroupService.saveEntityGroup(tenantId, parentEntityId, entityGroup);
    }

    private void createRelationFromIntegration(AbstractIntegration integration, EntityId entityId) {
        EntityRelation relation = new EntityRelation();
        relation.setFrom(integration.getId());
        relation.setTo(entityId);
        relation.setTypeGroup(RelationTypeGroup.COMMON);
        relation.setType(EntityRelation.INTEGRATION_TYPE);
        relationService.saveRelation(integration.getTenantId(), relation);
    }

    private void pushDeviceCreatedEventToRuleEngine(AbstractIntegration integration, Device device) {
        try {
            DeviceProfile deviceProfile = deviceProfileCache.find(device.getDeviceProfileId());
            RuleChainId ruleChainId;
            String queueName;

            if (deviceProfile == null) {
                ruleChainId = null;
                queueName = null;
            } else {
                ruleChainId = deviceProfile.getDefaultRuleChainId();
                queueName = deviceProfile.getDefaultQueueName();
            }

            JsonNode entityNode = JacksonUtil.valueToTree(device);
            ScMsg scMsg = ScMsg.newMsg()
                    .queueName(queueName)
                    .type(ScMsgType.ENTITY_CREATED)
                    .originator(device.getId())
                    .metaData(deviceActionScMsgMetaData(integration, device))
                    .data(JacksonUtil.toString(entityNode))
                    .ruleChainId(ruleChainId)
                    .build();

            process(device.getTenantId(), scMsg, null);
        } catch (IllegalArgumentException e) {
            log.warn("[{}] Failed to push device action to rule engine: {}", device.getId(), ScMsgType.ENTITY_CREATED.name(), e);
        }
    }

    private void pushAssetCreatedEventToRuleEngine(AbstractIntegration integration, Asset asset) {
        try {
            AssetProfile assetProfile = assetProfileCache.find(asset.getAssetProfileId());
            RuleChainId ruleChainId;
            String queueName;
            if (assetProfile == null) {
                ruleChainId = null;
                queueName = null;
            } else {
                ruleChainId = assetProfile.getDefaultRuleChainId();
                queueName = assetProfile.getDefaultQueueName();
            }
            JsonNode entityNode = JacksonUtil.valueToTree(asset);
            ScMsg scMsg = ScMsg.newMsg()
                    .queueName(queueName)
                    .type(ScMsgType.ENTITY_CREATED)
                    .originator(asset.getId())
                    .customerId(asset.getCustomerId())
                    .copyMetaData(assetActionScMsgMetaData(integration, asset))
                    .data(JacksonUtil.toString(entityNode))
                    .ruleChainId(ruleChainId)
                    .build();
            process(integration.getTenantId(), scMsg, null);
        } catch (IllegalArgumentException e) {
            log.warn("[{}] Failed to push asset action to rule engine: {}", asset.getId(), ScMsgType.ENTITY_CREATED.name(), e);
        }
    }


    private void pushEntityGroupCreatedEventToRuleEngine(AbstractIntegration integration, EntityGroup entityGroup) {
        try {
            JsonNode entityNode = JacksonUtil.valueToTree(entityGroup);
            ScMsg scMsg = ScMsg.newMsg()
                    .type(ScMsgType.ENTITY_CREATED)
                    .originator(entityGroup.getId())
                    .copyMetaData(getScMsgMetaData(integration))
                    .data(JacksonUtil.toString(entityNode))
                    .build();
            process(integration.getTenantId(), scMsg, null);
        } catch (IllegalArgumentException e) {
            log.warn("[{}] Failed to push entityGroup action to rule engine: {}", entityGroup.getId(), ScMsgType.ENTITY_CREATED.name(), e);
        }
    }

    private void pushCustomerCreatedEventToRuleEngine(AbstractIntegration integration, Customer customer) {
        try {
            JsonNode entityNode = JacksonUtil.valueToTree(customer);
            ScMsg scMsg = ScMsg.newMsg()
                    .type(ScMsgType.ENTITY_CREATED)
                    .originator(customer.getId())
                    .customerId(customer.getParentCustomerId())
                    .copyMetaData(getScMsgMetaData(integration))
                    .data(JacksonUtil.toString(entityNode))
                    .build();
            process(customer.getTenantId(), scMsg, null);
        } catch (IllegalArgumentException e) {
            log.warn("[{}] Failed to push customer action to rule engine: {}", customer.getId(), ScMsgType.ENTITY_CREATED.name(), e);
        }
    }

    private ScMsgMetaData deviceActionScMsgMetaData(AbstractIntegration integration, Device device) {
        return getActionScMsgMetaData(integration, device.getCustomerId());
    }

    private ScMsgMetaData assetActionScMsgMetaData(AbstractIntegration integration, Asset asset) {
        return getActionScMsgMetaData(integration, asset.getCustomerId());
    }

    private ScMsgMetaData getActionScMsgMetaData(AbstractIntegration integration, CustomerId customerId) {
        ScMsgMetaData metaData = getScMsgMetaData(integration);
        if (customerId != null && !customerId.isNullUid()) {
            metaData.putValue("customerId", customerId.toString());
        }
        return metaData;
    }

    private ScMsgMetaData getScMsgMetaData(AbstractIntegration integration) {
        ScMsgMetaData metaData = new ScMsgMetaData();
        metaData.putValue("integrationId", integration.getId().toString());
        metaData.putValue("integrationName", integration.getName());
        return metaData;
    }

    private void process(Asset asset, PostTelemetryMsg msg, IntegrationCallback<Void> callback) {
        try {
            if (msg.getTsKvListCount() == 0) {
                callback.onSuccess(null);
                return;
            }
            int dataPoints = 0;
            for (TransportProtos.TsKvListProto tsKv : msg.getTsKvListList()) {
                dataPoints += tsKv.getKvCount();
            }
            MsgPackCallback packCallback = new MsgPackCallback(msg.getTsKvListCount(), new ApiStatsProxyCallback<>(asset.getTenantId(), asset.getCustomerId(), dataPoints, callback));
            for (TransportProtos.TsKvListProto tsKv : msg.getTsKvListList()) {
                ScMsgMetaData metaData = new ScMsgMetaData();
                metaData.putValue("assetName", asset.getName());
                metaData.putValue("assetType", asset.getType());
                metaData.putValue("ts", tsKv.getTs() + "");
                JsonObject json = JsonUtils.getJsonObject(tsKv.getKvList());
                sendToRuleEngine(asset.getTenantId(), asset.getId(), asset.getAssetProfileId(),
                        asset.getCustomerId(), json, metaData, ScMsgType.POST_TELEMETRY_REQUEST, packCallback);
            }
        } catch (Exception e) {
            callback.onError(e);
        }
    }

    private void process(Asset asset, PostAttributeMsg msg, IntegrationCallback<Void> callback) {
        try {
            JsonObject json = JsonUtils.getJsonObject(msg.getKvList());
            ScMsgMetaData metaData = new ScMsgMetaData();
            metaData.putValue("assetName", asset.getName());
            metaData.putValue("assetType", asset.getType());
            sendToRuleEngine(asset.getTenantId(), asset.getId(), asset.getAssetProfileId(),
                    asset.getCustomerId(), json, metaData, ScMsgType.POST_ATTRIBUTES_REQUEST,
                    new IntegrationScQueueCallback(new ApiStatsProxyCallback<>(asset.getTenantId(), asset.getCustomerId(), msg.getKvList().size(), callback)));
        } catch (Exception e) {
            callback.onError(e);
        }
    }

    void sendToRuleEngine(TenantId tenantId, DeviceId deviceId, TransportProtos.SessionInfoProto sessionInfo, JsonObject json,
                          ScMsgMetaData metaData, ScMsgType msgType, ScQueueCallback callback) {
        DeviceProfileId deviceProfileId = new DeviceProfileId(new UUID(sessionInfo.getDeviceProfileIdMSB(), sessionInfo.getDeviceProfileIdLSB()));

        DeviceProfile deviceProfile = deviceProfileCache.get(tenantId, deviceProfileId);
        RuleChainId ruleChainId;
        String queueName;

        if (deviceProfile == null) {
            log.warn("[{}] Device profile is null!", deviceProfileId);
            ruleChainId = null;
            queueName = null;
        } else {
            ruleChainId = deviceProfile.getDefaultRuleChainId();
            queueName = deviceProfile.getDefaultQueueName();
        }

        ScMsg scMsg = ScMsg.newMsg()
                .queueName(queueName)
                .type(msgType)
                .originator(deviceId)
                .customerId(getCustomerId(sessionInfo))
                .copyMetaData(metaData)
                .data(gson.toJson(json))
                .ruleChainId(ruleChainId)
                .build();
        sendToRuleEngine(tenantId, scMsg, callback);
    }

    private void sendToRuleEngine(TenantId tenantId, AssetId assetId, AssetProfileId assetProfileId, CustomerId customerId, JsonObject json,
                                  ScMsgMetaData metaData, ScMsgType msgType, ScQueueCallback callback) {
        AssetProfile assetProfile = assetProfileCache.get(tenantId, assetProfileId);
        RuleChainId ruleChainId;
        String queueName;

        if (assetProfile == null) {
            log.warn("[{}] Asset profile is null!", assetProfileId);
            ruleChainId = null;
            queueName = null;
        } else {
            ruleChainId = assetProfile.getDefaultRuleChainId();
            queueName = assetProfile.getDefaultQueueName();
        }

        ScMsg scMsg = ScMsg.newMsg()
                .queueName(queueName)
                .type(msgType)
                .originator(assetId)
                .customerId(customerId)
                .copyMetaData(metaData)
                .data(gson.toJson(json))
                .ruleChainId(ruleChainId)
                .build();
        sendToRuleEngine(tenantId, scMsg, callback);
    }

    private void sendToRuleEngine(TenantId tenantId, ScMsg scMsg, ScQueueCallback callback) {
        ruleEngineProducerService.sendToRuleEngine(integrationRuleEngineMsgProducer, tenantId, scMsg, callback);
    }

    private class IntegrationScQueueCallback implements ScQueueCallback {

        private final IntegrationCallback<Void> callback;

        private IntegrationScQueueCallback(IntegrationCallback<Void> callback) {
            this.callback = callback;
        }

        @Override
        public void onSuccess(ScQueueMsgMetadata metadata) {
            try {
                DefaultPlatformIntegrationService.this.callbackExecutor.submit(() -> {
                    if (callback != null) {
                        callback.onSuccess(null);
                    }
                });
            } catch (Exception e) {
                log.warn("Failed to submit success callback", e);
                try {
                    if (callback != null) {
                        callback.onError(e);
                    }
                } catch (Exception inner) {
                    log.warn("Failed to invoke failure callback directly", inner);
                }
            }
        }

        @Override
        public void onFailure(Throwable t) {
            try {
                DefaultPlatformIntegrationService.this.callbackExecutor.submit(() -> {
                    if (callback != null) {
                        callback.onError(t);
                    }
                });
            } catch (Exception e) {
                log.warn("Failed to submit failure callback for error: {}", t.getMessage(), e);
                try {
                    if (callback != null) {
                        callback.onError(t);
                    }
                } catch (Exception inner) {
                    log.warn("Failed to invoke failure callback directly", inner);
                }
            }
        }

    }

    private class MsgPackCallback implements ScQueueCallback {

        private final AtomicInteger msgCount;
        private final AtomicBoolean completed = new AtomicBoolean(false);
        private final IntegrationCallback<Void> callback;

        public MsgPackCallback(Integer msgCount, IntegrationCallback<Void> callback) {
            this.msgCount = new AtomicInteger(msgCount);
            this.callback = callback;
        }

        @Override
        public void onSuccess(ScQueueMsgMetadata metadata) {
            if (msgCount.decrementAndGet() <= 0 && completed.compareAndSet(false, true) && callback != null) {
                try {
                    DefaultPlatformIntegrationService.this.callbackExecutor.submit(() -> callback.onSuccess(null));
                } catch (Exception e) {
                    log.warn("Failed to submit success callback", e);
                    try {
                        callback.onError(e);
                    } catch (Exception inner) {
                        log.warn("Failed to invoke failure callback directly", inner);
                    }
                }
            }
        }

        @Override
        public void onFailure(Throwable t) {
            if (completed.compareAndSet(false, true) && callback != null) {
                try {
                    DefaultPlatformIntegrationService.this.callbackExecutor.submit(() -> callback.onError(t));
                } catch (Exception e) {
                    log.warn("Failed to submit failure callback for error: {}", t.getMessage(), e);
                    try {
                        callback.onError(t);
                    } catch (Exception inner) {
                        log.warn("Failed to invoke failure callback directly", inner);
                    }
                }
            }
        }

    }

    private static class CompositeCallback implements IntegrationCallback<Void> {

        private final AtomicInteger pendingCount;
        private final IntegrationCallback<Void> callback;
        private final AtomicBoolean completed = new AtomicBoolean(false);

        public CompositeCallback(int operationCount, IntegrationCallback<Void> callback) {
            this.pendingCount = new AtomicInteger(operationCount);
            this.callback = callback;
        }

        @Override
        public void onSuccess(Void msg) {
            if (pendingCount.decrementAndGet() <= 0 && completed.compareAndSet(false, true) && callback != null) {
                callback.onSuccess(null);
            }
        }

        @Override
        public void onError(Throwable e) {
            if (completed.compareAndSet(false, true) && callback != null) {
                callback.onError(e);
            }
        }

    }

    private class ApiStatsProxyCallback<T> implements IntegrationCallback<T> {

        private final TenantId tenantId;
        private final CustomerId customerId;
        private final int dataPoints;
        private final IntegrationCallback<T> callback;

        public ApiStatsProxyCallback(TenantId tenantId, CustomerId customerId, int dataPoints, IntegrationCallback<T> callback) {
            this.tenantId = tenantId;
            this.customerId = customerId;
            this.dataPoints = dataPoints;
            this.callback = callback;
        }

        @Override
        public void onSuccess(T msg) {
            try {
                apiUsageReportClient.report(tenantId, customerId, ApiUsageRecordKey.TRANSPORT_MSG_COUNT, 1);
                apiUsageReportClient.report(tenantId, customerId, ApiUsageRecordKey.TRANSPORT_DP_COUNT, dataPoints);
            } finally {
                if (callback != null) {
                    callback.onSuccess(msg);
                }
            }
        }

        @Override
        public void onError(Throwable e) {
            if (callback != null) {
                callback.onError(e);
            }
        }

    }

    private static CustomerId getCustomerId(SessionInfoProto sessionInfo) {
        if (sessionInfo.getCustomerIdMSB() != 0 && sessionInfo.getCustomerIdLSB() != 0) {
            return new CustomerId(new UUID(sessionInfo.getCustomerIdMSB(), sessionInfo.getCustomerIdLSB()));
        }
        return null;
    }

    // Wraps a lock with a ref count so we can safely remove it from the map when no one needs it.
    // Plain computeIfAbsent + lock() has a gap where cleanup can remove the lock before it's held,
    // causing two threads to lock different instances and breaking mutual exclusion.
    private static class RefCountedLock {
        final ReentrantLock lock = new ReentrantLock();
        int refCount = 0; // only accessed under ConcurrentHashMap.compute()

    }

}
