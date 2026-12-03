// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service.api;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.server.common.data.ApiUsageRecordKey;
import com.sconnect.server.common.data.AssetCacheInfo;
import com.sconnect.server.common.data.AssetProfileCacheInfo;
import com.sconnect.server.common.data.DeviceCacheInfo;
import com.sconnect.server.common.data.DeviceProfileCacheInfo;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.AssetProfileId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.DeviceProfileId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.stats.MessagesStats;
import com.sconnect.server.common.stats.StatsFactory;
import com.sconnect.server.common.stats.StatsType;
import com.sconnect.server.common.stats.ScApiUsageReportClient;
import com.sconnect.server.common.transport.util.JsonUtils;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.gen.integration.AssetUplinkDataProto;
import com.sconnect.server.gen.integration.DeviceUplinkDataProto;
import com.sconnect.server.gen.integration.IntegrationApiRequestMsg;
import com.sconnect.server.gen.integration.IntegrationApiResponseMsg;
import com.sconnect.server.gen.integration.IntegrationInfoProto;
import com.sconnect.server.gen.integration.ScIntegrationEventProto;
import com.sconnect.server.gen.integration.ScIntegrationTsDataProto;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.DeviceActivityProto;
import com.sconnect.server.gen.transport.TransportProtos.GetQueueRoutingInfoResponseMsg;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.ScQueueRequestTemplate;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.ScRuleEngineProducerService;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;
import com.sconnect.server.service.cache.IntegrationExecutorAssetCache;
import com.sconnect.server.service.cache.IntegrationExecutorAssetProfileCache;
import com.sconnect.server.service.cache.IntegrationExecutorDeviceCache;
import com.sconnect.server.service.cache.IntegrationExecutorDeviceProfileCache;
import com.sconnect.server.service.data.EntityCacheKey;
import com.sconnect.server.service.data.EntityUplinkData;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Consumer;

@RequiredArgsConstructor
@Service
@Slf4j
public class DefaultIntegrationApiService implements IntegrationApiService {

    private static final String DEVICE_NAME_META = "deviceName";
    private static final String DEVICE_TYPE_META = "deviceType";
    private static final String ASSET_NAME_META = "assetName";
    private static final String ASSET_TYPE_META = "assetType";
    private static final String TS_META = "ts";

    private final StatsFactory statsFactory;
    @Lazy
    private final PartitionService partitionService;
    private final ScQueueProducerProvider producerProvider;
    @Lazy
    private final ScRuleEngineProducerService ruleEngineProducerService;
    @Lazy
    private final ScApiUsageReportClient apiUsageReportClient;

    private final IntegrationExecutorDeviceProfileCache deviceProfileCache;
    private final IntegrationExecutorAssetProfileCache assetProfileCache;
    private final IntegrationExecutorDeviceCache deviceCache;
    private final IntegrationExecutorAssetCache assetCache;

    private final ScQueueRequestTemplate<ScProtoQueueMsg<IntegrationApiRequestMsg>, ScProtoQueueMsg<IntegrationApiResponseMsg>> apiTemplate;

    @Value("${queue.integration_api.max_callback_threads:10}")
    private int maxCallbackThreads;

    private ExecutorService callbackExecutor;

    protected MessagesStats scCoreProducerStats;
    protected MessagesStats ruleEngineProducerStats;

    private final Gson gson = new Gson();

    @PostConstruct
    public void init() {
        this.callbackExecutor = SconnectExecutors.newWorkStealingPool(maxCallbackThreads, "integration-uplink-callback");
        this.scCoreProducerStats = statsFactory.createMessagesStats(StatsType.CORE.getName() + ".producer");
        this.ruleEngineProducerStats = statsFactory.createMessagesStats(StatsType.RULE_ENGINE.getName() + ".producer");
    }

    @PreDestroy
    public void destroy() {
        callbackExecutor.shutdown();
    }

    @Override
    public void sendUplinkData(Integration integration, IntegrationInfoProto proto, DeviceUplinkDataProto data, IntegrationCallback<Void> callback) {
        EntityUplinkData entityUplinkData = EntityUplinkData.builder()
                .name(data.getDeviceName())
                .type(data.getDeviceType())
                .label(data.getDeviceLabel())
                .customerName(data.getCustomerName())
                .groupName(data.getGroupName())
                .build();
        Futures.addCallback(deviceCache.getEntity(proto, entityUplinkData), new FutureCallback<>() {
            @Override
            public void onSuccess(DeviceCacheInfo device) {
                if (device == null) {
                    callback.onError(new RuntimeException("Device not found or failed to create: " + data.getDeviceName()));
                    return;
                }
                try {
                    // Integration ID is stored in SessionInfoProto's sessionId fields (repurposed)
                    TransportProtos.SessionInfoProto sessionInfo = ProtoUtils.toSessionInfo(integration.getUuidId(), device);
                    onActivity(device.tenantId(), new DeviceId(device.id()), integration, proto);
                    dispatchUplink(data.hasPostTelemetryMsg(), data.hasPostAttributesMsg(), callback,
                            composite -> process(sessionInfo, data.getPostTelemetryMsg(), composite),
                            composite -> process(sessionInfo, data.getPostAttributesMsg(), composite));
                } catch (Exception e) {
                    callback.onError(new RuntimeException("Failed to process device uplink data: " + data.getDeviceName(), e));
                }
            }

            @Override
            public void onFailure(Throwable t) {
                callback.onError(new RuntimeException("Failed to get device or create device: " + proto, t));
            }
        }, callbackExecutor);
    }

    @Override
    public void sendUplinkData(Integration integration, IntegrationInfoProto proto, AssetUplinkDataProto data, IntegrationCallback<Void> callback) {
        EntityUplinkData entityUplinkData = EntityUplinkData.builder()
                .name(data.getAssetName())
                .type(data.getAssetType())
                .label(data.getAssetLabel())
                .customerName(data.getCustomerName())
                .groupName(data.getGroupName())
                .build();
        Futures.addCallback(assetCache.getEntity(proto, entityUplinkData), new FutureCallback<>() {
            @Override
            public void onSuccess(AssetCacheInfo asset) {
                if (asset == null) {
                    callback.onError(new RuntimeException("Asset not found or failed to create: " + data.getAssetName()));
                    return;
                }
                try {
                    dispatchUplink(data.hasPostTelemetryMsg(), data.hasPostAttributesMsg(), callback,
                            composite -> process(asset, data.getPostTelemetryMsg(), integration.getId(), composite),
                            composite -> process(asset, data.getPostAttributesMsg(), integration.getId(), composite));
                } catch (Exception e) {
                    callback.onError(new RuntimeException("Failed to process asset uplink data: " + data.getAssetName(), e));
                }
            }

            @Override
            public void onFailure(Throwable t) {
                callback.onError(new RuntimeException("Failed to get or create asset: " + proto, t));
            }
        }, callbackExecutor);
    }

    private void dispatchUplink(boolean hasTelemetry, boolean hasAttributes, IntegrationCallback<Void> callback,
                                Consumer<IntegrationCallback<Void>> telemetryProcessor, Consumer<IntegrationCallback<Void>> attributesProcessor) {
        if (!hasTelemetry && !hasAttributes) {
            callback.onSuccess(null);
            return;
        }
        int operationCount = (hasTelemetry ? 1 : 0) + (hasAttributes ? 1 : 0);
        CompositeCallback compositeCallback = new CompositeCallback(operationCount, callback);
        if (hasTelemetry) {
            telemetryProcessor.accept(compositeCallback);
        }
        if (hasAttributes) {
            attributesProcessor.accept(compositeCallback);
        }
    }

    private void onActivity(TenantId tenantId, DeviceId deviceId, Integration integration, IntegrationInfoProto proto) {
        DeviceActivityProto deviceActivityProto = DeviceActivityProto.newBuilder()
                .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setDeviceIdMSB(deviceId.getId().getMostSignificantBits())
                .setDeviceIdLSB(deviceId.getId().getLeastSignificantBits())
                .setLastActivityTime(System.currentTimeMillis()).build();
        sendDeviceActivityData(integration, proto, deviceActivityProto, null);
    }

    @Override
    public void sendUplinkData(Integration integration, IntegrationInfoProto proto, ScMsg data, IntegrationCallback<Void> callback) {
        sendUplinkData(integration, proto, data, (b, _) -> b.setCustomScMsgProto(ScMsg.toProto(data)).build(), true, callback);
    }

    @Override
    public void sendDeviceActivityData(Integration integration, IntegrationInfoProto proto, DeviceActivityProto data, IntegrationCallback<Void> callback) {
        sendUplinkData(integration, proto, data, (b, _) -> b.setActivityProto(data).build(), false, callback);
    }

    @Override
    public List<GetQueueRoutingInfoResponseMsg> getQueueRoutingInfo(TransportProtos.GetAllQueueRoutingInfoRequestMsg msg) {
        ScProtoQueueMsg<IntegrationApiRequestMsg> protoMsg =
                new ScProtoQueueMsg<>(UUID.randomUUID(), IntegrationApiRequestMsg.newBuilder().setGetAllQueueRoutingInfoRequest(msg).build());
        try {
            ScProtoQueueMsg<IntegrationApiResponseMsg> response = apiTemplate.send(protoMsg).get(1, TimeUnit.MINUTES);
            return response.getValue().getGetQueueRoutingInfoResponseList();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        } catch (ExecutionException | TimeoutException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void sendEventData(TenantId tenantId, EntityId entityId, ScIntegrationEventProto data, IntegrationCallback<Void> callback) {
        pushToScCore(tenantId, entityId, entityId.getId(), ToCoreIntegrationMsg.newBuilder().setEventProto(data).build(), callback);
    }

    @Override
    public void sendTsData(TenantId tenantId, EntityId entityId, ScIntegrationTsDataProto tsData, IntegrationCallback<Void> callback) {
        pushToScCore(tenantId, entityId, entityId.getId(), ToCoreIntegrationMsg.newBuilder().setTsDataProto(tsData).build(), callback);
    }

    public <T> void sendUplinkData(Integration integration, IntegrationInfoProto proto, T data,
                                   BiFunction<ToCoreIntegrationMsg.Builder, T, ToCoreIntegrationMsg> messageConstructor, boolean addIntegration,
                                   IntegrationCallback<Void> callback) {
        var builder = ToCoreIntegrationMsg.newBuilder();
        if (addIntegration) {
            builder.setIntegration(proto);
        }
        var msg = messageConstructor.apply(builder, data);
        pushToScCore(integration.getTenantId(), integration.getId(), integration.getId().getId(), msg, callback);
    }

    private void pushToScCore(TenantId tenantId, EntityId partitionKey, UUID messageKey, ToCoreIntegrationMsg msg, IntegrationCallback<Void> callback) {
        var producer = producerProvider.getScCoreIntegrationMsgProducer();
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, tenantId, partitionKey).withTopic(producer.getDefaultTopic());
        if (log.isTraceEnabled()) {
            log.trace("[{}][{}] Pushing to topic {} message {}", tenantId, partitionKey, tpi.getFullTopicName(), msg);
        }
        scCoreProducerStats.incrementTotal();
        StatsScQueueCallback wrappedCallback = new StatsScQueueCallback(
                callback != null ? new IntegrationScQueueCallback(callbackExecutor, callback) : null, scCoreProducerStats);
        producer.send(tpi, new ScProtoQueueMsg<>(messageKey, msg), wrappedCallback);
    }

    private void process(TransportProtos.SessionInfoProto sessionInfo, TransportProtos.PostTelemetryMsg msg, IntegrationCallback<Void> callback) {
        TenantId tenantId = TenantId.fromUUID(new UUID(sessionInfo.getTenantIdMSB(), sessionInfo.getTenantIdLSB()));
        DeviceId deviceId = new DeviceId(new UUID(sessionInfo.getDeviceIdMSB(), sessionInfo.getDeviceIdLSB()));
        processTelemetry(tenantId, getCustomerId(sessionInfo), sessionInfo.getDeviceName(), sessionInfo.getDeviceType(),
                DEVICE_NAME_META, DEVICE_TYPE_META, msg,
                (json, metaData, msgType, cb) -> sendToRuleEngine(tenantId, deviceId, sessionInfo, json, metaData, msgType, cb),
                callback);
    }

    private void process(TransportProtos.SessionInfoProto sessionInfo, TransportProtos.PostAttributeMsg msg, IntegrationCallback<Void> callback) {
        TenantId tenantId = TenantId.fromUUID(new UUID(sessionInfo.getTenantIdMSB(), sessionInfo.getTenantIdLSB()));
        DeviceId deviceId = new DeviceId(new UUID(sessionInfo.getDeviceIdMSB(), sessionInfo.getDeviceIdLSB()));
        processAttributes(tenantId, getCustomerId(sessionInfo), sessionInfo.getDeviceName(), sessionInfo.getDeviceType(),
                DEVICE_NAME_META, DEVICE_TYPE_META, msg,
                (json, metaData, msgType, cb) -> sendToRuleEngine(tenantId, deviceId, sessionInfo, json, metaData, msgType, cb),
                callback);
    }

    private void process(AssetCacheInfo asset, TransportProtos.PostTelemetryMsg msg, IntegrationId integrationId, IntegrationCallback<Void> callback) {
        processTelemetry(asset.tenantId(), asset.customerId(), asset.name(), asset.type(),
                ASSET_NAME_META, ASSET_TYPE_META, msg,
                (json, metaData, msgType, cb) -> sendToRuleEngine(asset.tenantId(),
                        new AssetId(asset.id()), asset.type(), asset.assetProfileId(), asset.customerId(), json, metaData, msgType, integrationId, cb),
                callback);
    }

    private void process(AssetCacheInfo asset, TransportProtos.PostAttributeMsg msg, IntegrationId integrationId, IntegrationCallback<Void> callback) {
        processAttributes(asset.tenantId(), asset.customerId(), asset.name(), asset.type(),
                ASSET_NAME_META, ASSET_TYPE_META, msg,
                (json, metaData, msgType, cb) -> sendToRuleEngine(asset.tenantId(),
                        new AssetId(asset.id()), asset.type(), asset.assetProfileId(), asset.customerId(), json, metaData, msgType, integrationId, cb),
                callback);
    }

    private void processTelemetry(TenantId tenantId, CustomerId customerId, String entityName, String entityType,
                                  String nameMetaKey, String typeMetaKey, TransportProtos.PostTelemetryMsg msg,
                                  ScMsgSender sender, IntegrationCallback<Void> callback) {
        if (msg.getTsKvListCount() == 0) {
            callback.onSuccess(null);
            return;
        }
        int dataPoints = 0;
        for (TransportProtos.TsKvListProto tsKv : msg.getTsKvListList()) {
            dataPoints += tsKv.getKvCount();
        }
        MsgPackCallback packCallback = new MsgPackCallback(msg.getTsKvListCount(),
                new ApiStatsProxyCallback<>(tenantId, customerId, dataPoints, callback));
        for (TransportProtos.TsKvListProto tsKv : msg.getTsKvListList()) {
            ScMsgMetaData metaData = new ScMsgMetaData();
            metaData.putValue(nameMetaKey, entityName);
            metaData.putValue(typeMetaKey, entityType);
            metaData.putValue(TS_META, tsKv.getTs() + "");
            JsonObject json = JsonUtils.getJsonObject(tsKv.getKvList());
            sender.send(json, metaData, ScMsgType.POST_TELEMETRY_REQUEST, packCallback);
        }
    }

    private void processAttributes(TenantId tenantId, CustomerId customerId, String entityName, String entityType, String nameMetaKey, String typeMetaKey,
                                   TransportProtos.PostAttributeMsg msg, ScMsgSender sender, IntegrationCallback<Void> callback) {
        JsonObject json = JsonUtils.getJsonObject(msg.getKvList());
        ScMsgMetaData metaData = new ScMsgMetaData();
        metaData.putValue(nameMetaKey, entityName);
        metaData.putValue(typeMetaKey, entityType);
        sender.send(json, metaData, ScMsgType.POST_ATTRIBUTES_REQUEST,
                new MsgPackCallback(1, new ApiStatsProxyCallback<>(tenantId, customerId, msg.getKvList().size(), callback)));
    }

    private void sendToRuleEngine(TenantId tenantId, AssetId assetId, String type, AssetProfileId assetProfileId, CustomerId customerId, JsonObject json,
                                  ScMsgMetaData metaData, ScMsgType msgType, IntegrationId integrationId, ScQueueCallback callback) {
        ListenableFuture<AssetProfileCacheInfo> future = assetProfileCache.getProfile(assetProfileId.getId(), EntityCacheKey.builder().tenantId(tenantId).name(type).build());
        Futures.addCallback(future, new FutureCallback<>() {
            @Override
            public void onSuccess(AssetProfileCacheInfo assetProfile) {
                dispatchToRuleEngine(tenantId, assetId, customerId, assetProfile.defaultRuleChainId(),
                        assetProfile.defaultQueueName(), json, metaData, msgType, callback);
            }

            @Override
            public void onFailure(Throwable t) {
                log.error("[{}] Failed to fetch asset profile {} to send into rule engine for integration {}", tenantId, type, integrationId, t);
                callback.onFailure(t);
            }
        }, callbackExecutor);
    }

    void sendToRuleEngine(TenantId tenantId, DeviceId deviceId, TransportProtos.SessionInfoProto sessionInfo, JsonObject json,
                          ScMsgMetaData metaData, ScMsgType msgType, ScQueueCallback callback) {
        DeviceProfileId deviceProfileId = new DeviceProfileId(new UUID(sessionInfo.getDeviceProfileIdMSB(), sessionInfo.getDeviceProfileIdLSB()));
        ListenableFuture<DeviceProfileCacheInfo> future = deviceProfileCache.getProfile(deviceProfileId.getId(), EntityCacheKey.builder().tenantId(tenantId).name(sessionInfo.getDeviceType()).build());
        Futures.addCallback(future, new FutureCallback<>() {
            @Override
            public void onSuccess(DeviceProfileCacheInfo deviceProfile) {
                dispatchToRuleEngine(tenantId, deviceId, getCustomerId(sessionInfo), deviceProfile.defaultRuleChainId(),
                        deviceProfile.defaultQueueName(), json, metaData, msgType, callback);
            }

            @Override
            public void onFailure(Throwable t) {
                log.error("[{}] Failed to fetch device profile {} to send into rule engine for integration {}", tenantId, sessionInfo.getDeviceType(),
                        new IntegrationId(new UUID(sessionInfo.getSessionIdMSB(), sessionInfo.getSessionIdLSB())), t);
                callback.onFailure(t);
            }
        }, callbackExecutor);
    }

    private void dispatchToRuleEngine(TenantId tenantId, EntityId originator, CustomerId customerId,
                                      RuleChainId ruleChainId, String queueName, JsonObject json,
                                      ScMsgMetaData metaData, ScMsgType msgType, ScQueueCallback callback) {
        log.debug("[{}] Send msg to rule engine for {} {} using queue {} and ruleChain {}", tenantId, originator.getEntityType(), originator, queueName, ruleChainId);
        ScMsg scMsg = ScMsg.newMsg()
                .queueName(queueName)
                .type(msgType)
                .originator(originator)
                .customerId(customerId)
                .metaData(metaData)
                .data(gson.toJson(json))
                .ruleChainId(ruleChainId)
                .build();
        ruleEngineProducerStats.incrementTotal();
        ruleEngineProducerService.sendToRuleEngine(producerProvider.getRuleEngineMsgProducer(), tenantId, scMsg, callback);
    }

    private CustomerId getCustomerId(TransportProtos.SessionInfoProto sessionInfo) {
        if (sessionInfo.getCustomerIdMSB() != 0 && sessionInfo.getCustomerIdLSB() != 0) {
            return new CustomerId(new UUID(sessionInfo.getCustomerIdMSB(), sessionInfo.getCustomerIdLSB()));
        }
        return null;
    }

    @FunctionalInterface
    private interface ScMsgSender {
        void send(JsonObject json, ScMsgMetaData metaData, ScMsgType msgType, ScQueueCallback callback);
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
                submit(() -> callback.onSuccess(null), null);
            }
        }

        @Override
        public void onFailure(Throwable t) {
            if (completed.compareAndSet(false, true) && callback != null) {
                submit(() -> callback.onError(t), t);
            }
        }

        private void submit(Runnable task, Throwable originalError) {
            try {
                callbackExecutor.submit(task);
            } catch (Exception e) {
                log.warn("Failed to submit callback", e);
                callback.onError(originalError != null ? originalError : e);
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

}
