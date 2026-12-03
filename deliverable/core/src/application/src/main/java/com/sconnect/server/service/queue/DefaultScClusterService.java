// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.queue;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.SetCache;
import com.sconnect.integration.api.data.IntegrationDownlinkMsg;
import com.sconnect.server.cache.ScTransactionalCache;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.ApiUsageState;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.HasName;
import com.sconnect.server.common.data.HasRuleEngineProfile;
import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.agent.AgentAppEvent;
import com.sconnect.server.common.data.agent.ProcessingStartStatus;
import com.sconnect.server.common.data.agent.AgentAppUnitInfo;
import com.sconnect.server.common.data.agent.AgentBulkAction;
import com.sconnect.server.common.data.agent.BulkOperationRequest;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.cf.CalculatedField;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.AssetProfileId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.DeviceProfileId;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.data.queue.Queue;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ToDeviceActorNotificationMsg;
import com.sconnect.server.common.msg.edge.EdgeEventUpdateMsg;
import com.sconnect.server.common.msg.edge.EdgeHighPriorityMsg;
import com.sconnect.server.common.msg.edge.FromEdgeSyncResponse;
import com.sconnect.server.common.msg.edge.ToEdgeSyncRequest;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.msg.rpc.FromDeviceRpcResponse;
import com.sconnect.server.common.msg.rule.engine.DeviceEdgeUpdateMsg;
import com.sconnect.server.common.msg.rule.engine.DeviceNameOrTypeUpdateMsg;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.dao.edge.EdgeService;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.AgentAppEventNotificationProto;
import com.sconnect.server.gen.transport.TransportProtos.LogStreamRequestProto;
import com.sconnect.server.gen.transport.TransportProtos.ComponentLifecycleMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.DeviceStateServiceMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.EdgeNotificationMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.EntityDeleteMsg;
import com.sconnect.server.gen.transport.TransportProtos.FromDeviceRPCResponseProto;
import com.sconnect.server.gen.transport.TransportProtos.IntegrationDownlinkMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.QueueDeleteMsg;
import com.sconnect.server.gen.transport.TransportProtos.QueueUpdateMsg;
import com.sconnect.server.gen.transport.TransportProtos.ResourceDeleteMsg;
import com.sconnect.server.gen.transport.TransportProtos.ResourceUpdateMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToAgentNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToScReportNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToVersionControlServiceMsg;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.MultipleScQueueCallbackWrapper;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.ScRuleEngineProducerService;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.discovery.event.ServiceListChangedEvent;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;
import com.sconnect.server.service.executors.DbCallbackExecutorService;
import com.sconnect.server.service.gateway_device.GatewayNotificationsService;
import com.sconnect.server.dao.ota.OtaPackageStateService;
import com.sconnect.server.service.profile.ScAssetProfileCache;
import com.sconnect.server.service.profile.ScDeviceProfileCache;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static com.sconnect.server.common.util.ProtoUtils.toProto;

@Service
@Slf4j
@RequiredArgsConstructor
public class DefaultScClusterService implements ScClusterService {

    @Value("${cluster.stats.enabled:false}")
    private boolean statsEnabled;
    @Value("${edges.enabled:true}")
    protected boolean edgesEnabled;

    private final AtomicInteger toCoreMsgs = new AtomicInteger(0);
    private final AtomicInteger toCoreNfs = new AtomicInteger(0);
    private final AtomicInteger toIntegrationExecutorNfs = new AtomicInteger(0);
    private final AtomicInteger toRuleEngineMsgs = new AtomicInteger(0);
    private final AtomicInteger toRuleEngineNfs = new AtomicInteger(0);
    private final AtomicInteger toTransportNfs = new AtomicInteger(0);
    private final AtomicInteger toEdgeMsgs = new AtomicInteger(0);
    private final AtomicInteger toEdgeNfs = new AtomicInteger(0);
    private final AtomicInteger skippedUnknownServiceNfs = new AtomicInteger(0);

    private static final int RECENTLY_SEEN_SERVICES_MAX_SIZE = 1024;
    // serviceType:serviceId -> seen. Bounded LRU of cluster members ever observed, used to grace a service id that is
    // briefly missing from the live snapshot (see isUnknownService). Fed from ServiceListChangedEvent.
    private final SetCache<String> recentlySeenServices = SetCache.boundedBySize(RECENTLY_SEEN_SERVICES_MAX_SIZE);

    @Autowired
    private PartitionService partitionService;

    @Autowired
    private ScQueueProducerProvider producerProvider;

    @Autowired
    private ScRuleEngineProducerService ruleEngineProducerService;

    @Autowired
    @Lazy
    private OtaPackageStateService otaPackageStateService;

    private final TopicService topicService;
    private final ScDeviceProfileCache deviceProfileCache;
    private final ScAssetProfileCache assetProfileCache;
    private final GatewayNotificationsService gatewayNotificationsService;
    private final EntityGroupService entityGroupService;
    private final EdgeService edgeService;
    private final ScTransactionalCache<EdgeId, String> edgeIdServiceIdCache;
    private final DbCallbackExecutorService dbCallbackExecutor;
    private final ScTransactionalCache<AgentId, String> agentIdServiceIdCache;

    @Override
    public void pushMsgToCore(TenantId tenantId, EntityId entityId, ToCoreMsg msg, ScQueueCallback callback) {
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, tenantId, entityId);
        producerProvider.getScCoreMsgProducer().send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), msg), callback);
        toCoreMsgs.incrementAndGet();
    }

    @Override
    public void pushMsgToCore(TopicPartitionInfo tpi, UUID msgId, ToCoreMsg msg, ScQueueCallback callback) {
        producerProvider.getScCoreMsgProducer().send(tpi, new ScProtoQueueMsg<>(msgId, msg), callback);
        toCoreMsgs.incrementAndGet();
    }

    @Override
    public void pushMsgToCore(ToDeviceActorNotificationMsg msg, ScQueueCallback callback) {
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, msg.getTenantId(), msg.getDeviceId());
        log.trace("PUSHING msg: {} to:{}", msg, tpi);
        ToCoreMsg toCoreMsg = ToCoreMsg.newBuilder().setToDeviceActorNotification(toProto(msg)).build();
        producerProvider.getScCoreMsgProducer().send(tpi, new ScProtoQueueMsg<>(msg.getDeviceId().getId(), toCoreMsg), callback);
        toCoreMsgs.incrementAndGet();
    }

    @Override
    public void broadcastToCore(ToCoreNotificationMsg toCoreMsg) {
        UUID msgId = UUID.randomUUID();
        ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> toCoreNfProducer = producerProvider.getScCoreNotificationsMsgProducer();
        Set<String> scCoreServices = partitionService.getAllServiceIds(ServiceType.SC_CORE);
        for (String serviceId : scCoreServices) {
            TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_CORE, serviceId);
            toCoreNfProducer.send(tpi, new ScProtoQueueMsg<>(msgId, toCoreMsg), null);
            toCoreNfs.incrementAndGet();
        }
    }

    @Override
    public void broadcastToRuleEngine(ToRuleEngineNotificationMsg toRuleEngineMsg) {
        UUID msgId = UUID.randomUUID();
        ScQueueProducer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> toRuleEngineNfProducer =
                producerProvider.getRuleEngineNotificationsMsgProducer();
        // Unlike broadcast(ComponentLifecycleMsg), the core service ids are not subtracted: a monolith is one
        // process running both consumers, and the second arrival loses the reconvergence tryLock without doing
        // any work. Subtracting would instead make a rule-engine-only signal skip monolith nodes entirely.
        Set<String> scRuleEngineServices = partitionService.getAllServiceIds(ServiceType.SC_RULE_ENGINE);
        for (String serviceId : scRuleEngineServices) {
            TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_RULE_ENGINE, serviceId);
            toRuleEngineNfProducer.send(tpi, new ScProtoQueueMsg<>(msgId, toRuleEngineMsg), null);
            toRuleEngineNfs.incrementAndGet();
        }
    }

    @Override
    public void broadcastToCalculatedFields(ToCalculatedFieldNotificationMsg toCfMsg, ScQueueCallback callback) {
        UUID msgId = UUID.randomUUID();
        ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> toCfProducer = producerProvider.getCalculatedFieldsNotificationsMsgProducer();
        Set<String> scReServices = partitionService.getAllServiceIds(ServiceType.SC_RULE_ENGINE);
        MultipleScQueueCallbackWrapper callbackWrapper = new MultipleScQueueCallbackWrapper(scReServices.size(), callback);
        for (String serviceId : scReServices) {
            TopicPartitionInfo tpi = topicService.getCalculatedFieldNotificationsTopic(serviceId);
            toCfProducer.send(tpi, new ScProtoQueueMsg<>(msgId, toCfMsg), callbackWrapper);
            toRuleEngineNfs.incrementAndGet();
        }
    }

    @Override
    public void pushMsgToVersionControl(TenantId tenantId, ToVersionControlServiceMsg msg, ScQueueCallback callback) {
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_VC_EXECUTOR, TenantId.SYS_TENANT_ID, tenantId);
        log.trace("PUSHING msg: {} to:{}", msg, tpi);
        producerProvider.getScVersionControlMsgProducer().send(tpi, new ScProtoQueueMsg<>(tenantId.getId(), msg), callback);
        toCoreMsgs.incrementAndGet();
    }

    @Override
    public void pushNotificationToCore(String serviceId, IntegrationDownlinkMsg downlink, ScQueueCallback callback) {
        TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_CORE, serviceId);
        IntegrationDownlinkMsgProto.Builder builder = IntegrationDownlinkMsgProto.newBuilder()
                .setTenantIdMSB(downlink.getTenantId().getId().getMostSignificantBits())
                .setTenantIdLSB(downlink.getTenantId().getId().getLeastSignificantBits())
                .setIntegrationIdMSB(downlink.getIntegrationId().getId().getMostSignificantBits())
                .setIntegrationIdLSB(downlink.getIntegrationId().getId().getLeastSignificantBits())
                .setDataProto(ScMsg.toProto(downlink.getScMsg()));
        ToCoreNotificationMsg msg = ToCoreNotificationMsg.newBuilder().setIntegrationDownlinkMsg(builder).build();
        producerProvider.getScCoreNotificationsMsgProducer().send(tpi, new ScProtoQueueMsg<>(downlink.getScMsg().getId(), msg), callback);
        toCoreNfs.incrementAndGet();
    }

    @Override
    public void pushNotificationToCore(String serviceId, FromDeviceRpcResponse response, ScQueueCallback callback) {
        if (isUnknownService(ServiceType.SC_CORE, serviceId)) {
            skipNotificationToUnknownService(ServiceType.SC_CORE, serviceId, callback);
            return;
        }
        TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_CORE, serviceId);
        log.trace("PUSHING msg: {} to core: {}", response, tpi);
        var builder = prepareRPCResponseProto(response);
        ToCoreNotificationMsg msg = ToCoreNotificationMsg.newBuilder().setFromDeviceRpcResponse(builder).build();
        producerProvider.getScCoreNotificationsMsgProducer().send(tpi, new ScProtoQueueMsg<>(response.getId(), msg), callback);
        toCoreNfs.incrementAndGet();
    }

    @Override
    public void pushNotificationToCore(String targetServiceId, TransportProtos.RestApiCallResponseMsgProto responseMsgProto, ScQueueCallback callback) {
        if (isUnknownService(ServiceType.SC_CORE, targetServiceId)) {
            skipNotificationToUnknownService(ServiceType.SC_CORE, targetServiceId, callback);
            return;
        }
        TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_CORE, targetServiceId);
        ToCoreNotificationMsg msg = ToCoreNotificationMsg.newBuilder().setRestApiCallResponseMsg(responseMsgProto).build();
        producerProvider.getScCoreNotificationsMsgProducer().send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), msg), callback);
        toCoreNfs.incrementAndGet();
    }

    /**
     * Per-service notification topics ({@code <notifications-topic>.<serviceId>}) are auto-created by the producer on
     * first send. A {@code serviceId} that is not a member of the cluster - e.g. a stale node id or a value injected
     * via message metadata - would therefore create an orphan topic that nobody ever consumes and that is never
     * cleaned up. To prevent that, notifications whose target service id is not a current member of the cluster are
     * skipped.
     * <p>
     * This is a safety net for never-real ids, not a precise gatekeeper, so it is deliberately lenient. A service id is
     * treated as known if it is either a current member ({@link PartitionService#isKnownServiceId}) or a recently seen
     * one ({@link #recentlySeenServices}). The recently-seen grace covers nodes that are briefly absent from the live
     * snapshot - a discovery-propagation lag, a rolling restart or a transient scale-down - so legitimate replies to
     * them are not dropped; genuine non-delivery to a node that is actually gone is already handled by the caller-side
     * RPC/REST timeout. The check also fails open while the cluster topology is not yet known (empty/absent membership,
     * e.g. right after startup).
     */
    private boolean isUnknownService(ServiceType serviceType, String serviceId) {
        if (serviceId == null || serviceId.isEmpty()) {
            return true;
        }
        if (partitionService.isKnownServiceId(serviceType, serviceId)) {
            return false; // currently a live member
        }
        Set<String> serviceIds = partitionService.getAllServiceIds(serviceType);
        if (serviceIds == null || serviceIds.isEmpty()) {
            return false; // topology not known yet - fail open
        }
        return !recentlySeenServices.contains(recentlySeenServiceKey(serviceType, serviceId));
    }

    private void skipNotificationToUnknownService(ServiceType serviceType, String serviceId, ScQueueCallback callback) {
        log.debug("Skipping notification push to unknown {} service id [{}]", serviceType, serviceId);
        skippedUnknownServiceNfs.incrementAndGet();
        if (callback != null) {
            // Deliberate skip - the target is not a cluster member. Complete the callback as a no-op success,
            // matching pushNotificationToTransport, so callers don't treat an intentional skip as a delivery error.
            callback.onSuccess(null);
        }
    }

    /**
     * Records every observed cluster member so that {@link #isUnknownService} can grace a service id that has dropped
     * out of the live snapshot (propagation lag, rolling restart, transient scale-down) instead of dropping
     * notifications to it. Bounded by {@link #RECENTLY_SEEN_SERVICES_MAX_SIZE} with LRU eviction, so an id that is gone
     * for good eventually ages out and the guard tightens again. Discovery events are change-only, so this never
     * removes entries - it only adds; the live-snapshot check in {@link #isUnknownService} stays authoritative for
     * current members.
     */
    @EventListener
    public void onServiceListChanged(ServiceListChangedEvent event) {
        rememberSeenService(event.getCurrentService());
        List<TransportProtos.ServiceInfo> otherServices = event.getOtherServices();
        if (otherServices != null) {
            otherServices.forEach(this::rememberSeenService);
        }
    }

    private void rememberSeenService(TransportProtos.ServiceInfo serviceInfo) {
        if (serviceInfo == null) {
            return;
        }
        String serviceId = serviceInfo.getServiceId();
        if (serviceId == null || serviceId.isEmpty()) {
            return;
        }
        for (String serviceType : serviceInfo.getServiceTypesList()) {
            recentlySeenServices.add(recentlySeenServiceKey(serviceType, serviceId));
        }
    }

    private static String recentlySeenServiceKey(ServiceType serviceType, String serviceId) {
        return recentlySeenServiceKey(serviceType.name(), serviceId);
    }

    private static String recentlySeenServiceKey(String serviceType, String serviceId) {
        return serviceType + ":" + serviceId;
    }

    @Override
    public void pushMsgToRuleEngine(TopicPartitionInfo tpi, UUID msgId, ToRuleEngineMsg msg, ScQueueCallback callback) {
        log.trace("PUSHING msg: {} to:{}", msg, tpi);
        producerProvider.getRuleEngineMsgProducer().send(tpi, new ScProtoQueueMsg<>(msgId, msg), callback);
        toRuleEngineMsgs.incrementAndGet();
    }

    @Override
    public void pushMsgToRuleEngine(TenantId tenantId, EntityId entityId, ScMsg scMsg, ScQueueCallback callback) {
        pushMsgToRuleEngine(tenantId, entityId, scMsg, false, callback);
    }

    @Override
    public void pushMsgToRuleEngine(TenantId tenantId, EntityId entityId, ScMsg scMsg, boolean useQueueFromScMsg, ScQueueCallback callback) {
        if (tenantId == null || tenantId.isNullUid()) {
            if (entityId.getEntityType().equals(EntityType.TENANT)) {
                tenantId = TenantId.fromUUID(entityId.getId());
            } else {
                log.warn("[{}][{}] Received invalid message: {}", tenantId, entityId, scMsg);
                return;
            }
        } else {
            HasRuleEngineProfile ruleEngineProfile = getRuleEngineProfileForEntityOrElseNull(tenantId, entityId, scMsg);
            scMsg = transformMsg(scMsg, ruleEngineProfile, useQueueFromScMsg);
        }
        ruleEngineProducerService.sendToRuleEngine(producerProvider.getRuleEngineMsgProducer(), tenantId, scMsg, callback);
        toRuleEngineMsgs.incrementAndGet();
    }

    HasRuleEngineProfile getRuleEngineProfileForEntityOrElseNull(TenantId tenantId, EntityId entityId, ScMsg scMsg) {
        if (entityId.getEntityType().equals(EntityType.DEVICE)) {
            if (ScMsgType.ENTITY_DELETED.equals(scMsg.getInternalType())) {
                try {
                    Device deletedDevice = JacksonUtil.fromString(scMsg.getData(), Device.class);
                    if (deletedDevice == null) {
                        return null;
                    }
                    return deviceProfileCache.get(tenantId, deletedDevice.getDeviceProfileId());
                } catch (Exception e) {
                    log.warn("[{}][{}] Failed to deserialize device: {}", tenantId, entityId, scMsg, e);
                    return null;
                }
            } else {
                return deviceProfileCache.get(tenantId, new DeviceId(entityId.getId()));
            }
        } else if (entityId.getEntityType().equals(EntityType.DEVICE_PROFILE)) {
            return deviceProfileCache.get(tenantId, new DeviceProfileId(entityId.getId()));
        } else if (entityId.getEntityType().equals(EntityType.ASSET)) {
            if (ScMsgType.ENTITY_DELETED.equals(scMsg.getInternalType())) {
                try {
                    Asset deletedAsset = JacksonUtil.fromString(scMsg.getData(), Asset.class);
                    if (deletedAsset == null) {
                        return null;
                    }
                    return assetProfileCache.get(tenantId, deletedAsset.getAssetProfileId());
                } catch (Exception e) {
                    log.warn("[{}][{}] Failed to deserialize asset: {}", tenantId, entityId, scMsg, e);
                    return null;
                }
            } else {
                return assetProfileCache.get(tenantId, new AssetId(entityId.getId()));
            }
        } else if (entityId.getEntityType().equals(EntityType.ASSET_PROFILE)) {
            return assetProfileCache.get(tenantId, new AssetProfileId(entityId.getId()));
        }
        return null;
    }

    private ScMsg transformMsg(ScMsg scMsg, HasRuleEngineProfile ruleEngineProfile, boolean useQueueFromScMsg) {
        if (ruleEngineProfile != null) {
            RuleChainId targetRuleChainId = ruleEngineProfile.getDefaultRuleChainId();
            String targetQueueName = useQueueFromScMsg ? scMsg.getQueueName() : ruleEngineProfile.getDefaultQueueName();

            boolean isRuleChainTransform = targetRuleChainId != null && !targetRuleChainId.equals(scMsg.getRuleChainId());
            boolean isQueueTransform = targetQueueName != null && !targetQueueName.equals(scMsg.getQueueName());

            if (isRuleChainTransform && isQueueTransform) {
                scMsg = scMsg.transform()
                        .queueName(targetQueueName)
                        .ruleChainId(targetRuleChainId)
                        .build();
            } else if (isRuleChainTransform) {
                scMsg = scMsg.transform()
                        .ruleChainId(targetRuleChainId)
                        .build();
            } else if (isQueueTransform) {
                scMsg = scMsg.transform(targetQueueName);
            }
        }
        return scMsg;
    }

    @Override
    public void pushNotificationToRuleEngine(String serviceId, FromDeviceRpcResponse response, ScQueueCallback callback) {
        if (isUnknownService(ServiceType.SC_RULE_ENGINE, serviceId)) {
            skipNotificationToUnknownService(ServiceType.SC_RULE_ENGINE, serviceId, callback);
            return;
        }
        TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_RULE_ENGINE, serviceId);
        log.trace("PUSHING msg: {} to rule engine: {}", response, tpi);
        var builder = prepareRPCResponseProto(response);
        ToRuleEngineNotificationMsg msg = ToRuleEngineNotificationMsg.newBuilder().setFromDeviceRpcResponse(builder).build();
        producerProvider.getRuleEngineNotificationsMsgProducer().send(tpi, new ScProtoQueueMsg<>(response.getId(), msg), callback);
        toRuleEngineNfs.incrementAndGet();
    }

    @Override
    public void pushNotificationToTransport(String serviceId, ToTransportMsg response, ScQueueCallback callback) {
        if (isUnknownService(ServiceType.SC_TRANSPORT, serviceId)) {
            skipNotificationToUnknownService(ServiceType.SC_TRANSPORT, serviceId, callback);
            return;
        }
        TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_TRANSPORT, serviceId);
        log.trace("PUSHING msg: {} to:{}", response, tpi);
        producerProvider.getTransportNotificationsMsgProducer().send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), response), callback);
        toTransportNfs.incrementAndGet();
    }

    @Override
    public void pushMsgToCalculatedFields(TenantId tenantId, EntityId entityId, ToCalculatedFieldMsg msg, ScQueueCallback callback) {
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_RULE_ENGINE, DataConstants.CF_QUEUE_NAME, tenantId, entityId);
        pushMsgToCalculatedFields(tpi, UUID.randomUUID(), msg, callback);
    }

    @Override
    public void pushMsgToCalculatedFields(TopicPartitionInfo tpi, UUID msgId, ToCalculatedFieldMsg msg, ScQueueCallback callback) {
        log.trace("PUSHING msg: {} to:{}", msg, tpi);
        producerProvider.getCalculatedFieldsMsgProducer().send(tpi, new ScProtoQueueMsg<>(msgId, msg), callback);
        toRuleEngineMsgs.incrementAndGet(); // TODO: add separate counter when we will have new ServiceType.CALCULATED_FIELDS
    }

    @Override
    public void broadcastEntityStateChangeEvent(TenantId tenantId, EntityId entityId, ComponentLifecycleEvent state) {
        log.trace("[{}] Processing {} state change event: {}", tenantId, entityId.getEntityType(), state);
        broadcast(new ComponentLifecycleMsg(tenantId, entityId, state));
    }

    @Override
    public void onDeviceProfileChange(DeviceProfile deviceProfile, DeviceProfile oldDeviceProfile, ScQueueCallback callback) {
        boolean isFirmwareChanged = false;
        boolean isSoftwareChanged = false;
        if (oldDeviceProfile != null) {
            isFirmwareChanged = !Objects.equals(deviceProfile.getFirmwareId(), oldDeviceProfile.getFirmwareId());
            isSoftwareChanged = !Objects.equals(deviceProfile.getSoftwareId(), oldDeviceProfile.getSoftwareId());
        }
        broadcastEntityChangeToTransport(deviceProfile.getTenantId(), deviceProfile.getId(), deviceProfile, callback);
        broadcastEntityStateChangeEvent(deviceProfile.getTenantId(), deviceProfile.getId(),
                oldDeviceProfile == null ? ComponentLifecycleEvent.CREATED : ComponentLifecycleEvent.UPDATED);
        otaPackageStateService.update(deviceProfile, isFirmwareChanged, isSoftwareChanged);
    }

    @Override
    public void onTenantProfileChange(TenantProfile tenantProfile, ScQueueCallback callback) {
        broadcastEntityChangeToTransport(TenantId.SYS_TENANT_ID, tenantProfile.getId(), tenantProfile, callback);
    }

    @Override
    public void onTenantChange(Tenant tenant, ScQueueCallback callback) {
        broadcastEntityChangeToTransport(TenantId.SYS_TENANT_ID, tenant.getId(), tenant, callback);
    }

    @Override
    public void onApiStateChange(ApiUsageState apiUsageState, ScQueueCallback callback) {
        broadcastEntityChangeToTransport(apiUsageState.getTenantId(), apiUsageState.getId(), apiUsageState, callback);
        broadcast(new ComponentLifecycleMsg(apiUsageState.getTenantId(), apiUsageState.getId(), ComponentLifecycleEvent.UPDATED));
    }

    @Override
    public void onDeviceProfileDelete(DeviceProfile entity, ScQueueCallback callback) {
        broadcastEntityDeleteToTransport(entity.getTenantId(), entity.getId(), entity.getName(), callback);
    }

    @Override
    public void onTenantProfileDelete(TenantProfile entity, ScQueueCallback callback) {
        broadcastEntityDeleteToTransport(TenantId.SYS_TENANT_ID, entity.getId(), entity.getName(), callback);
    }

    @Override
    public void onTenantDelete(Tenant entity, ScQueueCallback callback) {
        broadcastEntityDeleteToTransport(TenantId.SYS_TENANT_ID, entity.getId(), entity.getName(), callback);
    }

    @Override
    public void onDeviceDeleted(TenantId tenantId, Device device, ScQueueCallback callback) {
        DeviceId deviceId = device.getId();
        gatewayNotificationsService.onDeviceDeleted(device);
        broadcastEntityDeleteToTransport(tenantId, deviceId, device.getName(), callback);
        sendDeviceStateServiceEvent(tenantId, deviceId, false, false, true);
        broadcastEntityStateChangeEvent(tenantId, deviceId, ComponentLifecycleEvent.DELETED);
    }

    @Override
    public void onAssetDeleted(TenantId tenantId, Asset asset, ScQueueCallback callback) {
        AssetId assetId = asset.getId();
        broadcastEntityStateChangeEvent(tenantId, assetId, ComponentLifecycleEvent.DELETED);
    }

    @Override
    public void onDeviceAssignedToTenant(TenantId oldTenantId, Device device) {
        onDeviceDeleted(oldTenantId, device, null);
        sendDeviceStateServiceEvent(device.getTenantId(), device.getId(), true, false, false);
    }

    @Override
    public void onResourceChange(ScResourceInfo resource, ScQueueCallback callback) {
        TenantId tenantId = resource.getTenantId();
        ScResourceId resourceId = resource.getId();
        if (resource.getResourceType() == ResourceType.LWM2M_MODEL) {
            log.trace("[{}][{}][{}] Processing change resource", tenantId, resource.getResourceType(), resource.getResourceKey());
            ResourceUpdateMsg resourceUpdateMsg = ResourceUpdateMsg.newBuilder()
                    .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                    .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                    .setResourceType(resource.getResourceType().name())
                    .setResourceKey(resource.getResourceKey())
                    .build();
            ToTransportMsg transportMsg = ToTransportMsg.newBuilder().setResourceUpdateMsg(resourceUpdateMsg).build();
            broadcast(transportMsg, DataConstants.LWM2M_TRANSPORT_NAME, callback);
        }
        broadcastEntityStateChangeEvent(tenantId, resourceId, ComponentLifecycleEvent.UPDATED);
    }

    @Override
    public void onResourceDeleted(ScResourceInfo resource, ScQueueCallback callback) {
        if (resource.getResourceType() == ResourceType.LWM2M_MODEL) {
            log.trace("[{}][{}][{}] Processing delete resource", resource.getTenantId(), resource.getResourceType(), resource.getResourceKey());
            ResourceDeleteMsg resourceDeleteMsg = ResourceDeleteMsg.newBuilder()
                    .setTenantIdMSB(resource.getTenantId().getId().getMostSignificantBits())
                    .setTenantIdLSB(resource.getTenantId().getId().getLeastSignificantBits())
                    .setResourceType(resource.getResourceType().name())
                    .setResourceKey(resource.getResourceKey())
                    .build();
            ToTransportMsg transportMsg = ToTransportMsg.newBuilder().setResourceDeleteMsg(resourceDeleteMsg).build();
            broadcast(transportMsg, DataConstants.LWM2M_TRANSPORT_NAME, callback);
        }
        broadcastEntityStateChangeEvent(resource.getTenantId(), resource.getId(), ComponentLifecycleEvent.DELETED);
    }

    @Override
    public void onUserUpdated(User user, User oldUser) {
        if (oldUser != null && !Objects.equals(user.getCustomMenuId(), oldUser.getCustomMenuId())) {
            UserId userId = user.getId();
            broadcastToCore(TransportProtos.ToCoreNotificationMsg.newBuilder()
                    .setCustomMenuCacheInvalidateMsg(TransportProtos.CustomMenuCacheInvalidateMsg.newBuilder()
                            .setUserIdMSB(userId.getId().getMostSignificantBits())
                            .setUserIdLSB(userId.getId().getLeastSignificantBits())
                            .build())
                    .build());
        }
    }

    @Override
    public void onCustomerUpdated(Customer customer, Customer oldCustomer) {
        if (oldCustomer != null && !Objects.equals(customer.getCustomMenuId(), oldCustomer.getCustomMenuId())) {
            CustomerId customerId = customer.getId();
            broadcastToCore(TransportProtos.ToCoreNotificationMsg.newBuilder()
                    .setCustomMenuCacheInvalidateMsg(TransportProtos.CustomMenuCacheInvalidateMsg.newBuilder()
                            .setCustomerIdMSB(customerId.getId().getMostSignificantBits())
                            .setCustomerIdLSB(customerId.getId().getLeastSignificantBits())
                            .build())
                    .build());
        }
        ComponentLifecycleMsg msg = ComponentLifecycleMsg.builder()
                .tenantId(customer.getTenantId())
                .entityId(customer.getId())
                .event(oldCustomer == null ? ComponentLifecycleEvent.CREATED : ComponentLifecycleEvent.UPDATED)
                .ownerChanged(oldCustomer != null && !customer.getOwnerId().equals(oldCustomer.getOwnerId()))
                .build();
        broadcast(msg);
    }

    private <T> void broadcastEntityChangeToTransport(TenantId tenantId, EntityId entityid, T entity, ScQueueCallback callback) {
        String entityName = (entity instanceof HasName) ? ((HasName) entity).getName() : entity.getClass().getName();
        log.trace("[{}][{}][{}] Processing [{}] change event", tenantId, entityid.getEntityType(), entityid.getId(), entityName);
        ToTransportMsg transportMsg = ToTransportMsg.newBuilder().setEntityUpdateMsg(ProtoUtils.toEntityUpdateProto(entity)).build();
        broadcast(transportMsg, callback);
    }

    private void broadcastEntityDeleteToTransport(TenantId tenantId, EntityId entityId, String name, ScQueueCallback callback) {
        log.trace("[{}][{}][{}] Processing [{}] delete event", tenantId, entityId.getEntityType(), entityId.getId(), name);
        EntityDeleteMsg entityDeleteMsg = EntityDeleteMsg.newBuilder()
                .setEntityType(entityId.getEntityType().name())
                .setEntityIdMSB(entityId.getId().getMostSignificantBits())
                .setEntityIdLSB(entityId.getId().getLeastSignificantBits())
                .build();
        ToTransportMsg transportMsg = ToTransportMsg.newBuilder().setEntityDeleteMsg(entityDeleteMsg).build();
        broadcast(transportMsg, callback);
    }

    private void broadcast(ToTransportMsg transportMsg, ScQueueCallback callback) {
        Set<String> scTransportServices = partitionService.getAllServiceIds(ServiceType.SC_TRANSPORT);
        broadcast(transportMsg, scTransportServices, callback);
    }

    private void broadcast(ToTransportMsg transportMsg, String transportType, ScQueueCallback callback) {
        Set<String> scTransportServices = partitionService.getAllServices(ServiceType.SC_TRANSPORT).stream()
                .filter(info -> info.getTransportsList().contains(transportType))
                .map(TransportProtos.ServiceInfo::getServiceId).collect(Collectors.toSet());
        broadcast(transportMsg, scTransportServices, callback);
    }

    private void broadcast(ToTransportMsg transportMsg, Set<String> scTransportServices, ScQueueCallback callback) {
        ScQueueProducer<ScProtoQueueMsg<ToTransportMsg>> toTransportNfProducer = producerProvider.getTransportNotificationsMsgProducer();
        ScQueueCallback proxyCallback = callback != null ? new MultipleScQueueCallbackWrapper(scTransportServices.size(), callback) : null;
        for (String transportServiceId : scTransportServices) {
            TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_TRANSPORT, transportServiceId);
            toTransportNfProducer.send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), transportMsg), proxyCallback);
            toTransportNfs.incrementAndGet();
        }
    }

    @Override
    public void pushMsgToEdge(TenantId tenantId, EntityId entityId, ToEdgeMsg msg, ScQueueCallback callback) {
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, DataConstants.EDGE_QUEUE_NAME, tenantId, entityId);
        ScQueueProducer<ScProtoQueueMsg<ToEdgeMsg>> toEdgeProducer = producerProvider.getScEdgeMsgProducer();
        toEdgeProducer.send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), msg), callback);
        toEdgeMsgs.incrementAndGet();
    }

    @Override
    public void onEdgeHighPriorityMsg(EdgeHighPriorityMsg msg) {
        log.trace("[{}] Processing edge event for edgeId: {}", msg.getTenantId(), msg.getEdgeEvent().getEdgeId());
        ToEdgeNotificationMsg toEdgeNotificationMsg = ToEdgeNotificationMsg.newBuilder().setEdgeHighPriority(toProto(msg)).build();
        processEdgeNotification(msg.getEdgeEvent().getEdgeId(), toEdgeNotificationMsg);
    }

    @Override
    public void onEdgeEventUpdate(EdgeEventUpdateMsg msg) {
        log.trace("[{}] Processing edge event update for edgeId: {}", msg.getTenantId(), msg.getEdgeId());
        ToEdgeNotificationMsg toEdgeNotificationMsg = ToEdgeNotificationMsg.newBuilder().setEdgeEventUpdate(toProto(msg)).build();
        processEdgeNotification(msg.getEdgeId(), toEdgeNotificationMsg);
    }

    @Override
    public void onEdgeStateChangeEvent(ComponentLifecycleMsg msg) {
        log.trace("[{}] Processing {} state change event: {}", msg.getTenantId(), EntityType.EDGE, msg.getEvent());
        ComponentLifecycleMsgProto componentLifecycleMsgProto = toProto(msg);
        ToEdgeNotificationMsg toEdgeNotificationMsg = ToEdgeNotificationMsg.newBuilder().setComponentLifecycle(componentLifecycleMsgProto).build();
        processEdgeNotification((EdgeId) msg.getEntityId(), toEdgeNotificationMsg);
    }

    @Override
    public void pushEdgeSyncRequestToEdge(ToEdgeSyncRequest request) {
        log.trace("[{}] Processing edge sync request for edgeId: {}", request.getTenantId(), request.getEdgeId());
        ToEdgeNotificationMsg toEdgeNotificationMsg = ToEdgeNotificationMsg.newBuilder().setToEdgeSyncRequest(toProto(request)).build();
        processEdgeNotification(request.getEdgeId(), toEdgeNotificationMsg);
    }

    @Override
    public void pushEdgeSyncResponseToCore(FromEdgeSyncResponse response, String requestServiceId) {
        log.trace("[{}] Processing edge sync response for edgeId: {}", response.getTenantId(), response.getEdgeId());
        ToEdgeNotificationMsg toEdgeNotificationMsg = ToEdgeNotificationMsg.newBuilder().setFromEdgeSyncResponse(toProto(response)).build();
        pushMsgToEdgeNotification(toEdgeNotificationMsg, requestServiceId);
    }

    private void processEdgeNotification(EdgeId edgeId, ToEdgeNotificationMsg toEdgeNotificationMsg) {
        if (edgesEnabled) {
            var serviceIdOpt = Optional.ofNullable(edgeIdServiceIdCache.get(edgeId));
            serviceIdOpt.ifPresentOrElse(
                    serviceId -> pushMsgToEdgeNotification(toEdgeNotificationMsg, serviceId.get()),
                    () -> broadcastEdgeNotification(edgeId, toEdgeNotificationMsg)
            );
        } else {
            log.trace("Edges disabled. Ignoring edge notification {} for edgeId: {}", toEdgeNotificationMsg, edgeId);
        }
    }

    private void pushMsgToEdgeNotification(ToEdgeNotificationMsg toEdgeNotificationMsg, String serviceId) {
        TopicPartitionInfo tpi = topicService.getEdgeNotificationsTopic(serviceId);
        ScQueueProducer<ScProtoQueueMsg<ToEdgeNotificationMsg>> toEdgeNotificationProducer = producerProvider.getScEdgeNotificationsMsgProducer();
        toEdgeNotificationProducer.send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), toEdgeNotificationMsg), null);
        toEdgeNfs.incrementAndGet();
    }

    private void broadcastEdgeNotification(EdgeId edgeId, ToEdgeNotificationMsg toEdgeNotificationMsg) {
        ScQueueProducer<ScProtoQueueMsg<ToEdgeNotificationMsg>> toEdgeNotificationProducer = producerProvider.getScEdgeNotificationsMsgProducer();
        Set<String> serviceIds = partitionService.getAllServiceIds(ServiceType.SC_CORE);
        for (String serviceId : serviceIds) {
            TopicPartitionInfo tpi = topicService.getEdgeNotificationsTopic(serviceId);
            toEdgeNotificationProducer.send(tpi, new ScProtoQueueMsg<>(edgeId.getId(), toEdgeNotificationMsg), null);
            toEdgeNfs.incrementAndGet();
        }
    }

    @Override
    public void broadcast(ComponentLifecycleMsg msg) {
        ComponentLifecycleMsgProto componentLifecycleMsgProto = toProto(msg);
        ScQueueProducer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> toRuleEngineProducer = producerProvider.getRuleEngineNotificationsMsgProducer();
        Set<String> scRuleEngineServices = partitionService.getAllServiceIds(ServiceType.SC_RULE_ENGINE);
        EntityType entityType = msg.getEntityId().getEntityType();

        boolean toIntegrationExecutor = entityType.isOneOf(EntityType.CONVERTER, EntityType.INTEGRATION);

        if (entityType.isOneOf(EntityType.TENANT, EntityType.TENANT_PROFILE, EntityType.DEVICE_PROFILE, EntityType.ASSET_PROFILE,
                EntityType.DEVICE, EntityType.ASSET) || toIntegrationExecutor) {
            ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> toIeNfProducer = producerProvider.getScIntegrationExecutorNotificationsMsgProducer();
            Set<String> scIeServices = partitionService.getAllServiceIds(ServiceType.SC_INTEGRATION_EXECUTOR);
            scIeServices.addAll(partitionService.getAllServiceIds(ServiceType.SC_CORE));
            for (String serviceId : scIeServices) {
                TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_INTEGRATION_EXECUTOR, serviceId);
                ToIntegrationExecutorNotificationMsg toIeMsg = ToIntegrationExecutorNotificationMsg.newBuilder().setComponentLifecycle(componentLifecycleMsgProto).build();
                toIeNfProducer.send(tpi, new ScProtoQueueMsg<>(msg.getEntityId().getId(), toIeMsg), null);
                toIntegrationExecutorNfs.incrementAndGet();
            }
        }

        boolean toCore = entityType.isOneOf(
                EntityType.TENANT,
                EntityType.API_USAGE_STATE,
                EntityType.ENTITY_VIEW,
                EntityType.NOTIFICATION_RULE,
                EntityType.CALCULATED_FIELD,
                EntityType.TENANT_PROFILE,
                EntityType.DEVICE_PROFILE,
                EntityType.ASSET_PROFILE,
                EntityType.JOB,
                EntityType.CALCULATED_FIELD,
                EntityType.SC_RESOURCE,
                EntityType.CUSTOMER,
                EntityType.USER)
                || (entityType == EntityType.ASSET && msg.getEvent() == ComponentLifecycleEvent.UPDATED)
                || (entityType == EntityType.DEVICE && msg.getEvent() == ComponentLifecycleEvent.UPDATED);

        boolean toRuleEngine = !toIntegrationExecutor;

        boolean toScReport = entityType.isOneOf(EntityType.JOB, EntityType.TENANT);
        Set<String> scReportServices = partitionService.getAllServiceIds(ServiceType.SC_REPORT);

        if (toCore) {
            ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> toCoreNfProducer = producerProvider.getScCoreNotificationsMsgProducer();
            Set<String> scCoreServices = partitionService.getAllServiceIds(ServiceType.SC_CORE);
            for (String serviceId : scCoreServices) {
                TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_CORE, serviceId);
                ToCoreNotificationMsg toCoreMsg = ToCoreNotificationMsg.newBuilder().setComponentLifecycle(componentLifecycleMsgProto).build();
                toCoreNfProducer.send(tpi, new ScProtoQueueMsg<>(msg.getEntityId().getId(), toCoreMsg), null);
                toCoreNfs.incrementAndGet();
            }
            // No need to push notifications twice
            scRuleEngineServices.removeAll(scCoreServices);
            scReportServices.removeAll(scCoreServices);
        }
        if (toRuleEngine) {
            for (String serviceId : scRuleEngineServices) {
                TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_RULE_ENGINE, serviceId);
                ToRuleEngineNotificationMsg toRuleEngineMsg = ToRuleEngineNotificationMsg.newBuilder().setComponentLifecycle(componentLifecycleMsgProto).build();
                toRuleEngineProducer.send(tpi, new ScProtoQueueMsg<>(msg.getEntityId().getId(), toRuleEngineMsg), null);
                toRuleEngineNfs.incrementAndGet();
            }
            scReportServices.removeAll(scRuleEngineServices);
        }
        if (toScReport) {
            ToScReportNotificationMsg toScReportMsg = ToScReportNotificationMsg.newBuilder()
                    .setComponentLifecycleMsg(componentLifecycleMsgProto)
                    .build();
            for (String serviceId : scReportServices) {
                TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_REPORT, serviceId);
                producerProvider.getScReportNotificationsMsgProducer().send(tpi, new ScProtoQueueMsg<>(msg.getEntityId().getId(), toScReportMsg), null);
            }
        }
    }

    @Scheduled(fixedDelayString = "${cluster.stats.print_interval_ms}")
    public void printStats() {
        if (statsEnabled) {
            int toCoreMsgCnt = toCoreMsgs.getAndSet(0);
            int toCoreNfsCnt = toCoreNfs.getAndSet(0);
            int toIeNfsCnt = toIntegrationExecutorNfs.getAndSet(0);
            int toRuleEngineMsgsCnt = toRuleEngineMsgs.getAndSet(0);
            int toRuleEngineNfsCnt = toRuleEngineNfs.getAndSet(0);
            int toTransportNfsCnt = toTransportNfs.getAndSet(0);
            int toEdgeMsgCnt = toEdgeMsgs.getAndSet(0);
            int toEdgeNfsCnt = toEdgeNfs.getAndSet(0);
            int skippedUnknownServiceNfsCnt = skippedUnknownServiceNfs.getAndSet(0);
            if (toCoreMsgCnt > 0 || toCoreNfsCnt > 0 || toIeNfsCnt > 0 || toRuleEngineMsgsCnt > 0 || toRuleEngineNfsCnt > 0 || toTransportNfsCnt > 0 || toEdgeMsgCnt > 0 || toEdgeNfsCnt > 0 || skippedUnknownServiceNfsCnt > 0) {
                log.info("To ScCore: [{}] messages [{}] notifications; To ScRuleEngine: [{}] messages [{}] notifications; To Transport: [{}] notifications; " +
                                "To Integration Executor: [{}] notifications; To Edge: [{}] messages [{}] notifications; Skipped notifications to unknown service id: [{}]",
                        toCoreMsgCnt, toCoreNfsCnt, toRuleEngineMsgsCnt, toRuleEngineNfsCnt, toTransportNfsCnt, toIeNfsCnt, toEdgeMsgCnt, toEdgeNfsCnt, skippedUnknownServiceNfsCnt);
            }
        }
    }

    private void sendDeviceStateServiceEvent(TenantId tenantId, DeviceId deviceId, boolean added, boolean updated, boolean deleted) {
        DeviceStateServiceMsgProto.Builder builder = DeviceStateServiceMsgProto.newBuilder();
        builder.setTenantIdMSB(tenantId.getId().getMostSignificantBits());
        builder.setTenantIdLSB(tenantId.getId().getLeastSignificantBits());
        builder.setDeviceIdMSB(deviceId.getId().getMostSignificantBits());
        builder.setDeviceIdLSB(deviceId.getId().getLeastSignificantBits());
        builder.setAdded(added);
        builder.setUpdated(updated);
        builder.setDeleted(deleted);
        DeviceStateServiceMsgProto msg = builder.build();
        pushMsgToCore(tenantId, deviceId, ToCoreMsg.newBuilder().setDeviceStateServiceMsg(msg).build(), null);
    }

    @Override
    public void onDeviceUpdated(Device entity, Device old) {
        var created = old == null;
        broadcastEntityChangeToTransport(entity.getTenantId(), entity.getId(), entity, null);

        var msg = ComponentLifecycleMsg.builder()
                .tenantId(entity.getTenantId())
                .entityId(entity.getId())
                .profileId(entity.getDeviceProfileId())
                .name(entity.getName());
        if (created) {
            msg.event(ComponentLifecycleEvent.CREATED);
        } else {
            boolean deviceNameChanged = !entity.getName().equals(old.getName());
            if (deviceNameChanged) {
                gatewayNotificationsService.onDeviceUpdated(entity, old);
            }
            boolean deviceProfileChanged = !entity.getDeviceProfileId().equals(old.getDeviceProfileId());
            if (deviceNameChanged || deviceProfileChanged) {
                pushMsgToCore(new DeviceNameOrTypeUpdateMsg(entity.getTenantId(), entity.getId(), entity.getName(), entity.getType()), null);
            }
            msg.event(ComponentLifecycleEvent.UPDATED)
                    .oldProfileId(old.getDeviceProfileId())
                    .ownerChanged(!entity.getOwnerId().equals(old.getOwnerId()))
                    .oldName(old.getName());
        }
        broadcast(msg.build());
        sendDeviceStateServiceEvent(entity.getTenantId(), entity.getId(), created, !created, false);
        otaPackageStateService.update(entity);
    }

    @Override
    public void onAssetUpdated(Asset entity, Asset old) {
        var created = old == null;
        var msg = ComponentLifecycleMsg.builder()
                .tenantId(entity.getTenantId())
                .entityId(entity.getId())
                .profileId(entity.getAssetProfileId())
                .name(entity.getName());
        if (created) {
            msg.event(ComponentLifecycleEvent.CREATED);
        } else {
            msg.event(ComponentLifecycleEvent.UPDATED)
                    .oldProfileId(old.getAssetProfileId())
                    .ownerChanged(!entity.getOwnerId().equals(old.getOwnerId()))
                    .oldName(old.getName());
        }
        broadcast(msg.build());
    }

    @Override
    public void onCalculatedFieldUpdated(CalculatedField calculatedField, CalculatedField oldCalculatedField, ScQueueCallback callback) {
        broadcastEntityStateChangeEvent(calculatedField.getTenantId(), calculatedField.getId(), oldCalculatedField == null ? ComponentLifecycleEvent.CREATED : ComponentLifecycleEvent.UPDATED);
    }

    @Override
    public void onCalculatedFieldDeleted(CalculatedField calculatedField, ScQueueCallback callback) {
        broadcastEntityStateChangeEvent(calculatedField.getTenantId(), calculatedField.getId(), ComponentLifecycleEvent.DELETED);
    }

    @Override
    public void onRelationUpdated(TenantId tenantId, EntityRelation entityRelation, ScQueueCallback callback) {
        ComponentLifecycleMsg msg = ComponentLifecycleMsg.builder()
                .tenantId(tenantId)
                .entityId(entityRelation.getFrom())
                .event(ComponentLifecycleEvent.RELATION_UPDATED)
                .info(JacksonUtil.valueToTree(entityRelation))
                .build();
        broadcast(msg);
    }

    @Override
    public void onRelationDeleted(TenantId tenantId, EntityRelation entityRelation, ScQueueCallback callback) {
        ComponentLifecycleMsg msg = ComponentLifecycleMsg.builder()
                .tenantId(tenantId)
                .entityId(entityRelation.getFrom())
                .event(ComponentLifecycleEvent.RELATION_DELETED)
                .info(JacksonUtil.valueToTree(entityRelation))
                .build();
        broadcast(msg);
    }

    @Override
    public void sendNotificationMsgToEdge(TenantId tenantId, EdgeId edgeId, EntityId entityId, String body,
                                          EdgeEventType type, EdgeEventActionType action, EdgeId originatorEdgeId) {
        sendNotificationMsgToEdge(tenantId, edgeId, entityId, body, type, action, null, null, originatorEdgeId);
    }

    @Override
    public void sendNotificationMsgToEdge(TenantId tenantId, EdgeId edgeId, EntityId entityId, String body,
                                          EdgeEventType type, EdgeEventActionType action,
                                          EntityType entityGroupType, EntityGroupId entityGroupId, EdgeId originatorEdgeId) {
        if (!edgesEnabled) {
            return;
        }
        if (type == null) {
            if (entityId != null) {
                type = EdgeUtils.getEdgeEventTypeByEntityType(entityId.getEntityType());
            } else {
                log.trace("[{}] entity id and type are null. Ignoring this notification", tenantId);
                return;
            }
            if (type == null) {
                log.trace("[{}] edge event type is null. Ignoring this notification [{}]", tenantId, entityId);
                return;
            }
        }
        EdgeNotificationMsgProto.Builder builder = EdgeNotificationMsgProto.newBuilder();
        builder.setTenantIdMSB(tenantId.getId().getMostSignificantBits());
        builder.setTenantIdLSB(tenantId.getId().getLeastSignificantBits());
        builder.setType(type.name());
        builder.setAction(action.name());
        if (entityId != null) {
            builder.setEntityIdMSB(entityId.getId().getMostSignificantBits());
            builder.setEntityIdLSB(entityId.getId().getLeastSignificantBits());
            builder.setEntityType(entityId.getEntityType().name());
        }
        if (edgeId != null) {
            builder.setEdgeIdMSB(edgeId.getId().getMostSignificantBits());
            builder.setEdgeIdLSB(edgeId.getId().getLeastSignificantBits());
        }
        if (body != null) {
            builder.setBody(body);
        }
        if (entityGroupType != null) {
            builder.setEntityGroupType(entityGroupType.name());
        }
        if (entityGroupId != null) {
            builder.setEntityGroupIdMSB(entityGroupId.getId().getMostSignificantBits());
            builder.setEntityGroupIdLSB(entityGroupId.getId().getLeastSignificantBits());
        }
        if (originatorEdgeId != null) {
            builder.setOriginatorEdgeIdMSB(originatorEdgeId.getId().getMostSignificantBits());
            builder.setOriginatorEdgeIdLSB(originatorEdgeId.getId().getLeastSignificantBits());
        }
        EdgeNotificationMsgProto msg = builder.build();
        log.trace("[{}] sending notification to edge service {}", tenantId.getId(), msg);
        pushMsgToEdge(tenantId, entityId != null ? entityId : tenantId, ToEdgeMsg.newBuilder().setEdgeNotificationMsg(msg).build(), null);

        if (entityId != null && (EntityType.DEVICE.equals(entityGroupType) || EntityType.DEVICE.equals(entityId.getEntityType()))) {
            pushDeviceUpdateMessage(tenantId, edgeId, entityId, action, entityGroupType);
        }
    }

    @Override
    public void onAgentAppEvent(TenantId tenantId, AgentId agentId, AgentAppEvent event) {
        AgentAppEventDelivery delivery = event.getStartStatus() == ProcessingStartStatus.DELIVERED
                ? AgentAppEventDelivery.DELIVERED : AgentAppEventDelivery.PENDING;
        sendAgentAppEventNotification(agentId, buildAgentAppEventProto(tenantId, agentId, event, delivery));
    }

    @Override
    public void onAgentAppEventCancelled(TenantId tenantId, AgentId agentId, AgentAppEvent event) {
        sendAgentAppEventNotification(agentId, buildAgentAppEventProto(tenantId, agentId, event, AgentAppEventDelivery.CANCELLED));
    }

    @Override
    public void startAgentLogStream(TenantId tenantId, AgentAppUnitInfo unitInfo) {
        sendAgentLogStreamRequest(tenantId, unitInfo, false);
    }

    @Override
    public void stopAgentLogStream(TenantId tenantId, AgentAppUnitInfo unitInfo) {
        sendAgentLogStreamRequest(tenantId, unitInfo, true);
    }

    private void sendAgentLogStreamRequest(TenantId tenantId, AgentAppUnitInfo unitInfo, boolean stop) {
        AgentId agentId = unitInfo.getAgentId();
        LogStreamRequestProto proto = LogStreamRequestProto.newBuilder()
                .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setAgentIdMSB(agentId.getId().getMostSignificantBits())
                .setAgentIdLSB(agentId.getId().getLeastSignificantBits())
                .setAgentUnitIdMSB(unitInfo.getId().getId().getMostSignificantBits())
                .setAgentUnitIdLSB(unitInfo.getId().getId().getLeastSignificantBits())
                .setProjectName(unitInfo.getProjectName())
                .setUnitIdentifier(unitInfo.getIdentifier())
                .setStop(stop)
                .build();
        routeToAgent(agentId, ToAgentNotificationMsg.newBuilder().setLogStreamRequest(proto).build());
    }

    private void sendAgentAppEventNotification(AgentId agentId, AgentAppEventNotificationProto proto) {
        routeToAgent(agentId, ToAgentNotificationMsg.newBuilder().setAgentAppEventNotification(proto).build());
    }

    private void routeToAgent(AgentId agentId, ToAgentNotificationMsg msg) {
        var cached = agentIdServiceIdCache.get(agentId);
        String serviceId = cached == null ? null : cached.get();
        if (serviceId != null) {
            pushMsgToAgentNotification(msg, serviceId);
        } else {
            broadcastAgentNotification(msg);
        }
    }

    private void broadcastAgentNotification(ToAgentNotificationMsg msg) {
        Set<String> serviceIds = partitionService.getAllServiceIds(ServiceType.SC_CORE);
        for (String serviceId : serviceIds) {
            pushMsgToAgentNotification(msg, serviceId);
        }
    }

    private enum AgentAppEventDelivery { PENDING, DELIVERED, CANCELLED }

    private AgentAppEventNotificationProto buildAgentAppEventProto(TenantId tenantId, AgentId agentId,
                                                                   AgentAppEvent event, AgentAppEventDelivery delivery) {
        return AgentAppEventNotificationProto.newBuilder()
                .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setAgentIdMSB(agentId.getId().getMostSignificantBits())
                .setAgentIdLSB(agentId.getId().getLeastSignificantBits())
                .setApplicationIdMSB(event.getApplicationId() != null ? event.getApplicationId().getId().getMostSignificantBits() : 0)
                .setApplicationIdLSB(event.getApplicationId() != null ? event.getApplicationId().getId().getLeastSignificantBits() : 0)
                .setEventIdMSB(event.getId().getId().getMostSignificantBits())
                .setEventIdLSB(event.getId().getId().getLeastSignificantBits())
                .setActionType(event.getActionType().name())
                .setDelivered(delivery == AgentAppEventDelivery.DELIVERED)
                .setCancelled(delivery == AgentAppEventDelivery.CANCELLED)
                .build();
    }

    private void pushMsgToAgentNotification(ToAgentNotificationMsg msg, String serviceId) {
        TopicPartitionInfo tpi = topicService.getAgentNotificationsTopic(serviceId);
        ScQueueProducer<ScProtoQueueMsg<ToAgentNotificationMsg>> producer = producerProvider.getScAgentNotificationsMsgProducer();
        producer.send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), msg), null);
    }

    @Override
    public void pushMsgToAgentBulkOps(AgentBulkAction bulkAction, BulkOperationRequest request) {
        UUID bulkActionId = bulkAction.getId().getId();
        UUID tenantId = bulkAction.getTenantId().getId();

        TransportProtos.AgentBulkOperationMsg.Builder builder = TransportProtos.AgentBulkOperationMsg.newBuilder()
                .setBulkActionIdMSB(bulkActionId.getMostSignificantBits())
                .setBulkActionIdLSB(bulkActionId.getLeastSignificantBits())
                .setTenantIdMSB(tenantId.getMostSignificantBits())
                .setTenantIdLSB(tenantId.getLeastSignificantBits())
                .setAgentProfileIdMSB(bulkAction.getAgentProfileId().getMostSignificantBits())
                .setAgentProfileIdLSB(bulkAction.getAgentProfileId().getLeastSignificantBits())
                .setApplicationProfileIdMSB(bulkAction.getApplicationProfileId().getMostSignificantBits())
                .setApplicationProfileIdLSB(bulkAction.getApplicationProfileId().getLeastSignificantBits())
                .setActionType(bulkAction.getActionType().name());

        if (request.getStepInputs() != null) {
            builder.setStepInputs(JacksonUtil.toString(request.getStepInputs()));
        }

        producerProvider.getScAgentBulkOpsMsgProducer().send(topicService.getAgentBulkOpsTopic(),
                new ScProtoQueueMsg<>(bulkActionId, builder.build()), null);
    }

    private void pushDeviceUpdateMessage(TenantId tenantId, EdgeId edgeId, EntityId entityId, EdgeEventActionType action, EntityType entityGroupType) {
        switch (entityId.getEntityType()) {
            case ENTITY_GROUP:
                if (EntityType.DEVICE.equals(entityGroupType)) {
                    switch (action) {
                        case ASSIGNED_TO_EDGE, UNASSIGNED_FROM_EDGE ->
                                pushDeviceUpdateMessageByEntityGroupId(tenantId, new EntityGroupId(entityId.getId()), edgeId, action);
                    }
                }
                break;
            case DEVICE:
                switch (action) {
                    case ADDED_TO_ENTITY_GROUP, REMOVED_FROM_ENTITY_GROUP -> {
                        EdgeId relatedEdgeId = findRelatedEdgeIdIfAny(tenantId, entityId);
                        log.trace("{} Going to send edge update notification for device actor, device id {}, edge id {}", tenantId, entityId, relatedEdgeId);

                        pushMsgToCore(new DeviceEdgeUpdateMsg(tenantId, new DeviceId(entityId.getId()), relatedEdgeId), null);
                    }
                }
        }
    }

    private void pushDeviceUpdateMessageByEntityGroupId(TenantId tenantId, EntityGroupId entityGroupId, EdgeId edgeId, EdgeEventActionType action) {
        ListenableFuture<List<EntityId>> entityIdsFuture = entityGroupService.findAllEntityIdsAsync(tenantId, entityGroupId, new PageLink(Integer.MAX_VALUE));
        Futures.addCallback(entityIdsFuture, new FutureCallback<>() {
            @Override
            public void onSuccess(@Nullable List<EntityId> entityIds) {
                if (entityIds != null && !entityIds.isEmpty()) {
                    for (EntityId entityId : entityIds) {
                        EdgeId relatedEdgeId = edgeId;
                        if (EdgeEventActionType.UNASSIGNED_FROM_EDGE.equals(action)) {
                            relatedEdgeId = findRelatedEdgeIdIfAny(tenantId, entityId);
                        }
                        log.trace("{} Going to send edge update notification for device actor, device id {}, edge id {}", tenantId, entityId, relatedEdgeId);
                        pushMsgToCore(new DeviceEdgeUpdateMsg(tenantId, new DeviceId(entityId.getId()), relatedEdgeId), null);
                    }
                } else {
                    log.trace("{} No entities found for the provided entity group {}", tenantId, entityGroupId);
                }
            }

            @Override
            public void onFailure(Throwable th) {
                log.error("[{}] Failed to find all entity ids, entityGroupId = {}", tenantId, entityGroupId, th);
            }
        }, dbCallbackExecutor);
    }

    private EdgeId findRelatedEdgeIdIfAny(TenantId tenantId, EntityId entityId) {
        PageData<EdgeId> pageData = edgeService.findRelatedEdgeIdsByEntityId(tenantId, entityId, new PageLink(1));
        return Optional.ofNullable(pageData).filter(pd -> pd.getTotalElements() > 0).map(pd -> pd.getData().get(0)).orElse(null);
    }

    private static FromDeviceRPCResponseProto.Builder prepareRPCResponseProto(FromDeviceRpcResponse response) {
        FromDeviceRPCResponseProto.Builder builder = FromDeviceRPCResponseProto.newBuilder()
                .setRequestIdMSB(response.getId().getMostSignificantBits())
                .setRequestIdLSB(response.getId().getLeastSignificantBits())
                .setError(response.getError().isPresent() ? response.getError().get().ordinal() : -1);
        response.getResponse().ifPresent(builder::setResponse);
        return builder;
    }

    @Override
    public void onQueuesUpdate(List<Queue> queues) {
        List<QueueUpdateMsg> queueUpdateMsgs = queues.stream()
                .map(queue -> QueueUpdateMsg.newBuilder()
                        .setTenantIdMSB(queue.getTenantId().getId().getMostSignificantBits())
                        .setTenantIdLSB(queue.getTenantId().getId().getLeastSignificantBits())
                        .setQueueIdMSB(queue.getId().getId().getMostSignificantBits())
                        .setQueueIdLSB(queue.getId().getId().getLeastSignificantBits())
                        .setQueueName(queue.getName())
                        .setQueueTopic(queue.getTopic())
                        .setPartitions(queue.getPartitions())
                        .setDuplicateMsgToAllPartitions(queue.isDuplicateMsgToAllPartitions())
                        .build())
                .collect(Collectors.toList());

        ToRuleEngineNotificationMsg ruleEngineMsg = ToRuleEngineNotificationMsg.newBuilder().addAllQueueUpdateMsgs(queueUpdateMsgs).build();
        ToCoreNotificationMsg coreMsg = ToCoreNotificationMsg.newBuilder().addAllQueueUpdateMsgs(queueUpdateMsgs).build();
        ToTransportMsg transportMsg = ToTransportMsg.newBuilder().addAllQueueUpdateMsgs(queueUpdateMsgs).build();
        doSendQueueNotifications(ruleEngineMsg, coreMsg, transportMsg);
    }

    @Override
    public void onQueuesDelete(List<Queue> queues) {
        List<QueueDeleteMsg> queueDeleteMsgs = queues.stream()
                .map(queue -> QueueDeleteMsg.newBuilder()
                        .setTenantIdMSB(queue.getTenantId().getId().getMostSignificantBits())
                        .setTenantIdLSB(queue.getTenantId().getId().getLeastSignificantBits())
                        .setQueueIdMSB(queue.getId().getId().getMostSignificantBits())
                        .setQueueIdLSB(queue.getId().getId().getLeastSignificantBits())
                        .setQueueName(queue.getName())
                        .build())
                .collect(Collectors.toList());

        ToRuleEngineNotificationMsg ruleEngineMsg = ToRuleEngineNotificationMsg.newBuilder().addAllQueueDeleteMsgs(queueDeleteMsgs).build();
        ToCoreNotificationMsg coreMsg = ToCoreNotificationMsg.newBuilder().addAllQueueDeleteMsgs(queueDeleteMsgs).build();
        ToTransportMsg transportMsg = ToTransportMsg.newBuilder().addAllQueueDeleteMsgs(queueDeleteMsgs).build();
        doSendQueueNotifications(ruleEngineMsg, coreMsg, transportMsg);
    }

    private void doSendQueueNotifications(ToRuleEngineNotificationMsg ruleEngineMsg, ToCoreNotificationMsg coreMsg, ToTransportMsg transportMsg) {
        Set<String> scRuleEngineServices = partitionService.getAllServiceIds(ServiceType.SC_RULE_ENGINE);
        Set<String> scCoreServices = partitionService.getAllServiceIds(ServiceType.SC_CORE);
        Set<String> scTransportServices = partitionService.getAllServiceIds(ServiceType.SC_TRANSPORT);
        // No need to push notifications twice
        scTransportServices.removeAll(scCoreServices);
        scCoreServices.removeAll(scRuleEngineServices);

        for (String ruleEngineServiceId : scRuleEngineServices) {
            TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_RULE_ENGINE, ruleEngineServiceId);
            producerProvider.getRuleEngineNotificationsMsgProducer().send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), ruleEngineMsg), null);
            toRuleEngineNfs.incrementAndGet();
        }
        for (String coreServiceId : scCoreServices) {
            TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_CORE, coreServiceId);
            producerProvider.getScCoreNotificationsMsgProducer().send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), coreMsg), null);
            toCoreNfs.incrementAndGet();
        }
        for (String transportServiceId : scTransportServices) {
            TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_TRANSPORT, transportServiceId);
            producerProvider.getTransportNotificationsMsgProducer().send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), transportMsg), null);
            toTransportNfs.incrementAndGet();
        }
    }

}
