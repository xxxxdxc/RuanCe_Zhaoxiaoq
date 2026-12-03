// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.subscription;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.util.ConcurrentReferenceHashMap;
import com.sconnect.common.util.DeduplicationUtil;
import com.sconnect.common.util.DonAsynchron;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.cache.limits.RateLimitService;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.alarm.AlarmInfo;
import com.sconnect.server.common.data.exception.TenantNotFoundException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.Aggregation;
import com.sconnect.server.common.data.kv.BaseReadTsKvQuery;
import com.sconnect.server.common.data.kv.BasicTsKvEntry;
import com.sconnect.server.common.data.kv.ReadTsKvQuery;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.data.limit.LimitedApi;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.msg.tools.ScRateLimitsException;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.timeseries.TimeseriesService;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.discovery.event.ClusterTopologyChangeEvent;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ws.WebSocketService;
import com.sconnect.server.service.ws.WebSocketSessionRef;
import com.sconnect.server.service.ws.notification.sub.NotificationRequestUpdate;
import com.sconnect.server.service.ws.notification.sub.NotificationsSubscriptionUpdate;
import com.sconnect.server.service.log.sub.LogsSubscriptionUpdate;
import com.sconnect.server.service.ws.telemetry.sub.AlarmSubscriptionUpdate;
import com.sconnect.server.service.ws.telemetry.sub.TelemetrySubscriptionUpdate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Slf4j
@ScCoreComponent
@Service
public class DefaultScLocalSubscriptionService implements ScLocalSubscriptionService {

    private final ConcurrentMap<String, ConcurrentMap<Integer, ScSubscription<?>>> subscriptionsBySessionId = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, ScEntityLocalSubsInfo> subscriptionsByEntityId = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, ScEntityUpdatesInfo> entityUpdates = new ConcurrentHashMap<>();

    private final AttributesService attrService;
    private final TimeseriesService tsService;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final PartitionService partitionService;
    private final ScClusterService clusterService;
    private final SubscriptionManagerService subscriptionManagerService;
    private final WebSocketService webSocketService;
    private final RateLimitService rateLimitService;

    private ExecutorService tsCallBackExecutor;
    private ScheduledExecutorService staleSessionCleanupExecutor;

    @Value("${server.ws.rate_limits.subscriptions_per_tenant:}")
    private String subscriptionsPerTenantRateLimit;
    @Value("${server.ws.rate_limits.subscriptions_per_user:}")
    private String subscriptionsPerUserRateLimit;

    public DefaultScLocalSubscriptionService(AttributesService attrService, TimeseriesService tsService, ScServiceInfoProvider serviceInfoProvider,
                                             PartitionService partitionService, ScClusterService clusterService,
                                             @Lazy SubscriptionManagerService subscriptionManagerService, @Lazy WebSocketService webSocketService,
                                             RateLimitService rateLimitService) {
        this.attrService = attrService;
        this.tsService = tsService;
        this.serviceInfoProvider = serviceInfoProvider;
        this.partitionService = partitionService;
        this.clusterService = clusterService;
        this.subscriptionManagerService = subscriptionManagerService;
        this.webSocketService = webSocketService;
        this.rateLimitService = rateLimitService;
    }

    private String serviceId;
    private ExecutorService subscriptionUpdateExecutor;

    private final ConcurrentReferenceHashMap<TenantId, Lock> locks = new ConcurrentReferenceHashMap<>(16, ConcurrentReferenceHashMap.ReferenceType.SOFT);

    @PostConstruct
    public void initExecutor() {
        subscriptionUpdateExecutor = SconnectExecutors.newWorkStealingPool(20, getClass());
        tsCallBackExecutor = Executors.newFixedThreadPool(8, SconnectThreadFactory.forName("ts-sub-callback")); //since we are using locks by TenantId
        serviceId = serviceInfoProvider.getServiceId();
        staleSessionCleanupExecutor = SconnectExecutors.newSingleThreadScheduledExecutor("stale-session-cleanup");
        staleSessionCleanupExecutor.scheduleWithFixedDelay(this::cleanupStaleSessions, 60, 60, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void shutdownExecutor() {
        if (subscriptionUpdateExecutor != null) {
            subscriptionUpdateExecutor.shutdownNow();
        }
        if (tsCallBackExecutor != null) {
            tsCallBackExecutor.shutdownNow();
        }
        if (staleSessionCleanupExecutor != null) {
            staleSessionCleanupExecutor.shutdownNow();
        }
    }

    @Override
    @EventListener(ClusterTopologyChangeEvent.class)
    public void onApplicationEvent(ClusterTopologyChangeEvent event) {
        if (event.getQueueKeys().stream().anyMatch(key -> ServiceType.SC_CORE.equals(key.getType()))) {
            /*
             * If the cluster topology has changed, we need to push all current subscriptions to SubscriptionManagerService again.
             * Otherwise, the SubscriptionManagerService may "forget" those subscriptions in case of restart.
             * Although this is resource consuming operation, it is cheaper than sending ping/pong commands periodically
             * It is also cheaper than caching the subscriptions by entity id and then lookup of those caches every time we have new telemetry in SubscriptionManagerService.
             * Even if we cache locally the list of active subscriptions by entity id, it is still time-consuming operation to get them from cache
             * Since number of subscriptions is usually much less than number of devices that are pushing data.
             */
            Map<TenantId, Set<UUID>> staleSubs = new HashMap<>();
            subscriptionsByEntityId.forEach((id, sub) -> {
                try {
                    pushSubEventToManagerService(sub.getTenantId(), sub.getEntityId(), sub.toEvent(ComponentLifecycleEvent.UPDATED));
                } catch (TenantNotFoundException e) {
                    staleSubs.computeIfAbsent(sub.getTenantId(), key -> new HashSet<>()).add(id);
                    log.warn("Cleaning up stale subscription {} for tenant {} due to TenantNotFoundException", id, sub.getTenantId());
                } catch (Exception e) {
                    log.error("Failed to push subscription {} to manager service", sub, e);
                }
            });
            staleSubs.forEach((tenantId, subs) -> {
                var subsLock = getSubsLock(tenantId);
                subsLock.lock();
                try {
                    subs.forEach(entityId -> {
                        subscriptionsByEntityId.remove(entityId);
                        entityUpdates.remove(entityId);
                    });
                } finally {
                    subsLock.unlock();
                }
            });
        }
    }

    @Override
    public void onCoreStartupMsg(TransportProtos.CoreStartupMsg coreStartupMsg) {
        subscriptionUpdateExecutor.submit(() -> {
            Set<Integer> partitions = new HashSet<>(coreStartupMsg.getPartitionsList());
            AtomicInteger counter = new AtomicInteger();
            subscriptionsByEntityId.values().forEach(sub -> {
                var tpi = partitionService.resolve(ServiceType.SC_CORE, sub.getTenantId(), sub.getEntityId());
                if (!tpi.isMyPartition() && partitions.contains(tpi.getPartition().orElse(Integer.MAX_VALUE))) {
                    pushToQueue(sub.getEntityId(), sub.toEvent(ComponentLifecycleEvent.UPDATED), tpi);
                    counter.incrementAndGet();
                }
            });
            log.info("[{}] Pushed {} subscriptions to [{}]", serviceId, counter.get(), coreStartupMsg.getServiceId());
        });
    }

    Lock getSubsLock(TenantId tenantId) {
        return locks.computeIfAbsent(tenantId, x -> new ReentrantLock());
    }

    @Override
    public void addSubscription(ScSubscription<?> subscription, WebSocketSessionRef sessionRef) {
        TenantId tenantId = subscription.getTenantId();
        EntityId entityId = subscription.getEntityId();
        if (!rateLimitService.checkRateLimit(LimitedApi.WS_SUBSCRIPTIONS, (Object) tenantId, subscriptionsPerTenantRateLimit)) {
            handleRateLimitError(subscription, sessionRef, "Exceeded rate limit for WS subscriptions per tenant");
            return;
        }
        if (sessionRef.getSecurityCtx() != null && !rateLimitService.checkRateLimit(LimitedApi.WS_SUBSCRIPTIONS, sessionRef.getSecurityCtx().getId(), subscriptionsPerUserRateLimit)) {
            handleRateLimitError(subscription, sessionRef, "Exceeded rate limit for WS subscriptions per user");
            return;
        }

        log.debug("[{}][{}] Register subscription: {}", tenantId, entityId, subscription);
        SubscriptionModificationResult result;
        final Lock subsLock = getSubsLock(tenantId);
        subsLock.lock();
        try {
            Map<Integer, ScSubscription<?>> sessionSubscriptions = subscriptionsBySessionId.computeIfAbsent(subscription.getSessionId(), k -> new ConcurrentHashMap<>());
            sessionSubscriptions.put(subscription.getSubscriptionId(), subscription);
            result = modifySubscription(tenantId, entityId, subscription, true);
        } finally {
            subsLock.unlock();
        }
        if (result.hasEvent()) {
            pushSubscriptionEvent(result);
        }
    }

    @Override
    public void onSubEventCallback(TransportProtos.ScEntitySubEventCallbackProto subEventCallback, ScCallback callback) {
        TenantId tenantId;
        if (subEventCallback.getTenantIdMSB() == 0 && subEventCallback.getTenantIdLSB() == 0) {
            tenantId = TenantId.SYS_TENANT_ID; //TODO: remove after release
        } else {
            tenantId = TenantId.fromUUID(new UUID(subEventCallback.getTenantIdMSB(), subEventCallback.getTenantIdLSB()));
        }
        UUID entityId = new UUID(subEventCallback.getEntityIdMSB(), subEventCallback.getEntityIdLSB());
        onSubEventCallback(tenantId, entityId, subEventCallback.getSeqNumber(), new ScEntityUpdatesInfo(subEventCallback.getAttributesUpdateTs(), subEventCallback.getTimeSeriesUpdateTs()), callback);
    }

    @Override
    public void onSubEventCallback(TenantId tenantId, EntityId entityId, int seqNumber, ScEntityUpdatesInfo entityUpdatesInfo, ScCallback callback) {
        onSubEventCallback(tenantId, entityId.getId(), seqNumber, entityUpdatesInfo, callback);
    }

    private void onSubEventCallback(TenantId tenantId, UUID entityId, int seqNumber, ScEntityUpdatesInfo entityUpdatesInfo, ScCallback callback) {
        log.debug("[{}][{}][{}] Processing sub event callback: {}.", tenantId, entityId, seqNumber, entityUpdatesInfo);
        entityUpdates.put(entityId, entityUpdatesInfo);
        Set<ScSubscription<?>> pendingSubs = null;
        Lock subsLock = getSubsLock(tenantId);
        subsLock.lock();
        try {
            ScEntityLocalSubsInfo entitySubs = subscriptionsByEntityId.get(entityId);
            if (entitySubs != null) {
                pendingSubs = entitySubs.clearPendingSubscriptions(seqNumber);
            }
        } finally {
            subsLock.unlock();
        }
        if (pendingSubs != null) {
            pendingSubs.forEach(this::checkMissedUpdates);
        }
        callback.onSuccess();
    }

    @Override
    public void cancelSubscription(TenantId tenantId, String sessionId, int subscriptionId) {
        log.debug("[{}][{}][{}] Going to remove subscription.", tenantId, sessionId, subscriptionId);
        SubscriptionModificationResult result = null;
        Lock subsLock = getSubsLock(tenantId);
        subsLock.lock();
        try {
            Map<Integer, ScSubscription<?>> sessionSubscriptions = subscriptionsBySessionId.get(sessionId);
            if (sessionSubscriptions != null) {
                ScSubscription<?> subscription = sessionSubscriptions.remove(subscriptionId);
                if (subscription != null) {
                    if (sessionSubscriptions.isEmpty()) {
                        subscriptionsBySessionId.remove(sessionId);
                    }
                    result = modifySubscription(subscription.getTenantId(), subscription.getEntityId(), subscription, false);
                } else {
                    log.debug("[{}][{}][{}] Subscription not found!", tenantId, sessionId, subscriptionId);
                }
            } else {
                log.debug("[{}][{}] No session subscriptions found!", tenantId, sessionId);
            }
        } finally {
            subsLock.unlock();
        }
        if (result != null && result.hasEvent()) {
            pushSubscriptionEvent(result);
        }
    }

    @Override
    public void cancelAllSessionSubscriptions(TenantId tenantId, String sessionId) {
        log.debug("[{}][{}] Going to remove session subscriptions.", tenantId, sessionId);
        Lock subsLock = getSubsLock(tenantId);
        subsLock.lock();
        try {
            Map<Integer, ScSubscription<?>> sessionSubscriptions = subscriptionsBySessionId.remove(sessionId);
            if (sessionSubscriptions != null) {
                Map<EntityId, List<ScSubscription<?>>> entitySubscriptions =
                        sessionSubscriptions.values().stream().collect(Collectors.groupingBy(ScSubscription::getEntityId));

                entitySubscriptions.forEach((entityId, subscriptions) -> {
                    ScEntitySubEvent event = removeAllSubscriptions(tenantId, entityId, subscriptions);
                    if (event != null) {
                        pushSubscriptionsEvent(tenantId, entityId, event);
                    }
                });
            } else {
                log.debug("[{}][{}] No session subscriptions found!", tenantId, sessionId);
            }
        } finally {
            subsLock.unlock();
        }
    }

    @Override
    public void onTimeSeriesUpdate(TransportProtos.ScSubUpdateProto proto, ScCallback callback) {
        //TODO: optimize to avoid re-wrapping from TsValueListProto -> List<KV> -> Map<String, List<Object>>. Low priority.
        onTimeSeriesUpdate(new UUID(proto.getEntityIdMSB(), proto.getEntityIdLSB()), ScSubscriptionUtils.fromProto(proto), callback);
    }

    @Override
    public void onTimeSeriesUpdate(EntityId entityId, List<TsKvEntry> data, ScCallback callback) {
        onTimeSeriesUpdate(entityId.getId(), data, callback);
    }

    private void onTimeSeriesUpdate(UUID entityId, List<TsKvEntry> data, ScCallback callback) {
        getEntityUpdatesInfo(entityId).timeSeriesUpdateTs = System.currentTimeMillis();
        processSubscriptionData(entityId,
                sub -> ScSubscriptionType.TIMESERIES.equals(sub.getType()),
                s -> {
                    ScTimeSeriesSubscription sub = (ScTimeSeriesSubscription) s;
                    List<TsKvEntry> updateData = null;
                    Map<String, Long> keyStates = sub.getKeyStates();
                    if (sub.isAllKeys()) {
                        if (sub.isLatestValues()) {
                            for (TsKvEntry kv : data) {
                                Long stateTs = keyStates.get(kv.getKey());
                                if (stateTs == null || kv.getTs() >= stateTs || kv.isDeletedEntry()) {
                                    if (updateData == null) {
                                        updateData = new ArrayList<>();
                                    }
                                    updateData.add(kv);
                                }
                            }
                        } else {
                            updateData = data;
                        }
                    } else {
                        for (TsKvEntry kv : data) {
                            Long stateTs = keyStates.get(kv.getKey());
                            if (stateTs != null) {
                                if (!sub.isLatestValues() || kv.getTs() >= stateTs || kv.isDeletedEntry()) {
                                    if (updateData == null) {
                                        updateData = new ArrayList<>();
                                    }
                                    updateData.add(kv);
                                }
                            }
                        }
                    }
                    if (updateData != null) {
                        TelemetrySubscriptionUpdate update = new TelemetrySubscriptionUpdate(sub.getSubscriptionId(), updateData);
                        update.getLatestValues().forEach((key, value) -> sub.getKeyStates().put(key, value));
                        subscriptionUpdateExecutor.submit(() -> sub.getUpdateProcessor().accept(sub, update));
                    }
                }, callback);
    }

    @Override
    public void onAttributesUpdate(TransportProtos.ScSubUpdateProto proto, ScCallback callback) {
        onAttributesUpdate(new UUID(proto.getEntityIdMSB(), proto.getEntityIdLSB()), proto.getScope(), ScSubscriptionUtils.fromProto(proto), callback);
    }

    @Override
    public void onAttributesUpdate(EntityId entityId, String scope, List<TsKvEntry> data, ScCallback callback) {
        onAttributesUpdate(entityId.getId(), scope, data, callback);
    }

    private void onAttributesUpdate(UUID entityId, String scope, List<TsKvEntry> data, ScCallback callback) {
        getEntityUpdatesInfo(entityId).attributesUpdateTs = System.currentTimeMillis();
        processSubscriptionData(entityId,
                sub -> ScSubscriptionType.ATTRIBUTES.equals(sub.getType()),
                s -> {
                    ScAttributeSubscription sub = (ScAttributeSubscription) s;
                    if (sub.getScope() == null || ScAttributeSubscriptionScope.ANY_SCOPE.equals(sub.getScope()) || sub.getScope().name().equals(scope)) {
                        List<TsKvEntry> updateData = null;
                        if (sub.isAllKeys()) {
                            updateData = data;
                        } else {
                            for (TsKvEntry kv : data) {
                                if (sub.getKeyStates().containsKey((kv.getKey()))) {
                                    if (updateData == null) {
                                        updateData = new ArrayList<>();
                                    }
                                    updateData.add(kv);
                                }
                            }
                        }
                        if (updateData != null) {
                            TelemetrySubscriptionUpdate update = new TelemetrySubscriptionUpdate(sub.getSubscriptionId(), updateData);
                            update.getLatestValues().forEach((key, value) -> sub.getKeyStates().put(key, value));
                            subscriptionUpdateExecutor.submit(() -> sub.getUpdateProcessor().accept(sub, update));
                        }
                    }
                }, callback);
    }

    @Override
    public void onAlarmUpdate(TransportProtos.ScAlarmSubUpdateProto proto, ScCallback callback) {
        onAlarmUpdate(new UUID(proto.getEntityIdMSB(), proto.getEntityIdLSB()), ScSubscriptionUtils.fromProto(proto), callback);
    }

    @Override
    public void onAlarmUpdate(EntityId entityId, AlarmInfo alarm, boolean deleted, ScCallback callback) {
        onAlarmUpdate(entityId.getId(), new AlarmSubscriptionUpdate(alarm, deleted), callback);
    }

    private void onAlarmUpdate(UUID entityId, AlarmSubscriptionUpdate update, ScCallback callback) {
        processSubscriptionData(entityId,
                sub -> ScSubscriptionType.ALARMS.equals(sub.getType()),
                update, callback);
    }

    @Override
    public void onNotificationUpdate(TransportProtos.NotificationsSubUpdateProto proto, ScCallback callback) {
        onNotificationUpdate(new UUID(proto.getEntityIdMSB(), proto.getEntityIdLSB()), ScSubscriptionUtils.fromProto(proto), callback);
    }

    @Override
    public void onNotificationUpdate(EntityId entityId, NotificationsSubscriptionUpdate update, ScCallback callback) {
        onNotificationUpdate(entityId.getId(), update, callback);
    }

    private void onNotificationUpdate(UUID entityId, NotificationsSubscriptionUpdate update, ScCallback callback) {
        processSubscriptionData(entityId,
                sub -> ScSubscriptionType.NOTIFICATIONS.equals(sub.getType()) || ScSubscriptionType.NOTIFICATIONS_COUNT.equals(sub.getType()),
                update, callback);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void onLogsUpdate(EntityId entityId, LogsSubscriptionUpdate update, ScCallback callback) {
        var subs = subscriptionsByEntityId.get(entityId.getId());
        if (subs != null) {
            subs.getSubs().forEach(s -> {
                if (ScSubscriptionType.LOGS.equals(s.getType())) {
                    ScSubscription<LogsSubscriptionUpdate> sub = (ScSubscription<LogsSubscriptionUpdate>) s;
                    sub.getUpdateProcessor().accept(sub, update);
                }
            });
        }
        callback.onSuccess();
    }

    @Override
    @SuppressWarnings("unchecked")
    public void onNotificationRequestUpdate(TenantId tenantId, NotificationRequestUpdate update, ScCallback callback) {
        log.trace("[{}] Received notification request update: {}", tenantId, update);
        NotificationsSubscriptionUpdate theUpdate = new NotificationsSubscriptionUpdate(update);
        subscriptionsByEntityId.values().forEach(subInfo -> {
            if (subInfo.isNf() && tenantId.equals(subInfo.getTenantId()) && EntityType.USER.equals(subInfo.getEntityId().getEntityType())) {
                subInfo.getSubs().forEach(s -> {
                    ScSubscription<NotificationsSubscriptionUpdate> sub = (ScSubscription<NotificationsSubscriptionUpdate>) s;
                    subscriptionUpdateExecutor.submit(() -> sub.getUpdateProcessor().accept(sub, theUpdate));
                });
            }
        });
        callback.onSuccess();
    }

    @SuppressWarnings("unchecked")
    private <T> void processSubscriptionData(UUID entityId,
                                             Predicate<ScSubscription<?>> filter,
                                             T data,
                                             ScCallback callback) {
        log.trace("[{}] Received subscription data: {}", entityId, data);
        var subs = subscriptionsByEntityId.get(entityId);
        if (subs != null) {
            subs.getSubs().forEach(s -> {
                if (filter.test(s)) {
                    subscriptionUpdateExecutor.submit(() -> {
                        ScSubscription<T> sub = (ScSubscription<T>) s;
                        sub.getUpdateProcessor().accept(sub, data);
                    });
                }
            });
        }
        callback.onSuccess();
    }

    private void processSubscriptionData(UUID entityId,
                                         Predicate<ScSubscription<?>> filter,
                                         Consumer<ScSubscription<?>> processor,
                                         ScCallback callback) {
        var subs = subscriptionsByEntityId.get(entityId);
        if (subs != null) {
            subs.getSubs().forEach(s -> {
                if (filter.test(s)) {
                    processor.accept(s);
                }
            });
        }
        callback.onSuccess();
    }

    private SubscriptionModificationResult modifySubscription(TenantId tenantId, EntityId entityId, ScSubscription<?> subscription, boolean add) {
        ScSubscription<?> missedUpdatesCandidate = null;
        ScEntitySubEvent event = null;
        try {
            ScEntityLocalSubsInfo entitySubs = subscriptionsByEntityId.computeIfAbsent(entityId.getId(), id -> new ScEntityLocalSubsInfo(tenantId, entityId));
            event = add ? entitySubs.add(subscription) : entitySubs.remove(subscription);
            if (entitySubs.isEmpty()) {
                subscriptionsByEntityId.remove(entityId.getId());
                entityUpdates.remove(entityId.getId());
            } else if (add) {
                missedUpdatesCandidate = entitySubs.registerPendingSubscription(subscription, event);
            }
        } catch (Exception e) {
            log.warn("[{}][{}] Failed to {} subscription {} due to ", tenantId, entityId, add ? "add" : "remove", subscription, e);
        }
        return new SubscriptionModificationResult(tenantId, entityId, subscription, missedUpdatesCandidate, event);
    }

    private ScEntitySubEvent removeAllSubscriptions(TenantId tenantId, EntityId entityId, List<ScSubscription<?>> subscriptions) {
        ScEntitySubEvent event = null;
        try {
            ScEntityLocalSubsInfo entitySubs = subscriptionsByEntityId.get(entityId.getId());
            event = entitySubs.removeAll(subscriptions);
            if (entitySubs.isEmpty()) {
                subscriptionsByEntityId.remove(entityId.getId());
                entityUpdates.remove(entityId.getId());
            }
        } catch (Exception e) {
            log.warn("[{}][{}] Failed to remove all subscriptions {} due to ", tenantId, entityId, subscriptions, e);
        }
        return event;
    }

    private void pushSubscriptionsEvent(TenantId tenantId, EntityId entityId, ScEntitySubEvent event) {
        try {
            log.trace("[{}][{}] Event: {}", tenantId, entityId, event);
            pushSubEventToManagerService(tenantId, entityId, event);
        } catch (Exception e) {
            log.warn("[{}][{}] Failed to push subscription event {} due to ", tenantId, entityId, event, e);
        }
    }

    private void pushSubscriptionEvent(SubscriptionModificationResult modificationResult) {
        try {
            ScEntitySubEvent event = modificationResult.getEvent();
            log.trace("[{}][{}][{}] Event: {}", modificationResult.getTenantId(), modificationResult.getEntityId(), modificationResult.getSubscription().getSubscriptionId(), event);
            pushSubEventToManagerService(modificationResult.getTenantId(), modificationResult.getEntityId(), event);
            ScSubscription<?> missedUpdatesCandidate = modificationResult.getMissedUpdatesCandidate();
            if (missedUpdatesCandidate != null) {
                checkMissedUpdates(missedUpdatesCandidate);
            }
        } catch (Exception e) {
            log.warn("[{}][{}] Failed to push subscription event {} due to ", modificationResult.getTenantId(), modificationResult.getEntityId(), modificationResult.getEvent(), e);
        }
    }

    private void pushSubEventToManagerService(TenantId tenantId, EntityId entityId, ScEntitySubEvent event) {
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, tenantId, entityId);
        if (tpi.isMyPartition()) {
            // Subscription is managed on the same server;
            subscriptionManagerService.onSubEvent(serviceId, event, ScCallback.EMPTY);
        } else {
            pushToQueue(entityId, event, tpi);
        }
    }

    private void pushToQueue(EntityId entityId, ScEntitySubEvent event, TopicPartitionInfo tpi) {
        clusterService.pushMsgToCore(tpi, entityId.getId(), ScSubscriptionUtils.toSubEventProto(serviceId, event), null);
    }

    private void checkMissedUpdates(ScSubscription<?> subscription) {
        log.trace("[{}][{}][{}] Check missed updates for subscription: {}",
                subscription.getTenantId(), subscription.getEntityId(), subscription.getSubscriptionId(), subscription);
        switch (subscription.getType()) {
            case TIMESERIES:
                handleNewTelemetrySubscription((ScTimeSeriesSubscription) subscription);
                break;
            case ATTRIBUTES:
                handleNewAttributeSubscription((ScAttributeSubscription) subscription);
                break;
        }
    }

    private void handleNewAttributeSubscription(ScAttributeSubscription subscription) {
        log.trace("[{}][{}][{}] Processing attribute subscription for entity [{}]",
                subscription.getTenantId(), subscription.getSessionId(), subscription.getSubscriptionId(), subscription.getEntityId());
        var entityUpdateInfo = entityUpdates.get(subscription.getEntityId().getId());
        if (entityUpdateInfo != null && entityUpdateInfo.attributesUpdateTs > 0 && subscription.getQueryTs() > entityUpdateInfo.attributesUpdateTs) {
            log.trace("[{}][{}][{}] No need to check for missed updates [{}]",
                    subscription.getTenantId(), subscription.getSessionId(), subscription.getSubscriptionId(), subscription.getEntityId());
            return;
        }
        final Map<String, Long> keyStates = subscription.getKeyStates();
        AttributeScope scope;
        if (subscription.getScope() != null && subscription.getScope().getAttributeScope() != null) {
            scope = subscription.getScope().getAttributeScope();
        } else {
            scope = AttributeScope.CLIENT_SCOPE;
        }
        DonAsynchron.withCallback(attrService.find(subscription.getTenantId(), subscription.getEntityId(), scope, keyStates.keySet()), values -> {
                    List<TsKvEntry> updates = new ArrayList<>();
                    values.forEach(latestEntry -> {
                        if (latestEntry.getLastUpdateTs() > keyStates.get(latestEntry.getKey())) {
                            updates.add(new BasicTsKvEntry(latestEntry.getLastUpdateTs(), latestEntry));
                        }
                    });
                    var missedUpdates = updates.stream().filter(u -> u.getValue() != null).collect(Collectors.toList());
                    if (!missedUpdates.isEmpty()) {
                        onAttributesUpdate(subscription.getEntityId(), scope.name(), missedUpdates, ScCallback.EMPTY);
                    }
                },
                e -> log.error("Failed to fetch missed updates.", e), tsCallBackExecutor);
    }

    private void handleNewTelemetrySubscription(ScTimeSeriesSubscription subscription) {
        log.trace("[{}][{}][{}] Processing telemetry subscription for entity [{}]",
                subscription.getTenantId(), subscription.getSessionId(), subscription.getSubscriptionId(), subscription.getEntityId());
        var entityUpdateInfo = entityUpdates.get(subscription.getEntityId().getId());
        if (entityUpdateInfo != null && entityUpdateInfo.timeSeriesUpdateTs > 0 && subscription.getQueryTs() > entityUpdateInfo.timeSeriesUpdateTs) {
            log.trace("[{}][{}][{}] No need to check for missed updates. time [{}][{}] diff: {}ms",
                    subscription.getTenantId(), subscription.getSessionId(), subscription.getSubscriptionId(), subscription.getQueryTs(), entityUpdateInfo.timeSeriesUpdateTs, subscription.getQueryTs() - entityUpdateInfo.timeSeriesUpdateTs);
            return;
        }

        long curTs = System.currentTimeMillis();

        if (subscription.isLatestValues()) {
            DonAsynchron.withCallback(tsService.findLatest(subscription.getTenantId(), subscription.getEntityId(), subscription.getKeyStates().keySet()),
                    missedUpdates -> {
                        if (missedUpdates != null && !missedUpdates.isEmpty()) {
                            missedUpdates = missedUpdates.stream().filter(u -> u.getValue() != null).collect(Collectors.toList());
                            if (!missedUpdates.isEmpty()) {
                                onTimeSeriesUpdate(subscription.getEntityId(), missedUpdates, ScCallback.EMPTY);
                            }
                        }
                    },
                    e -> log.error("Failed to fetch missed updates.", e),
                    tsCallBackExecutor);
        } else {
            List<ReadTsKvQuery> queries = new ArrayList<>();
            subscription.getKeyStates().forEach((key, value) -> {
                if (curTs > value) {
                    long startTs = subscription.getStartTime() > 0 ? Math.max(subscription.getStartTime(), value + 1L) : (value + 1L);
                    long endTs = subscription.getEndTime() > 0 ? Math.min(subscription.getEndTime(), curTs) : curTs;
                    queries.add(new BaseReadTsKvQuery(key, startTs, endTs, 0, 1000, Aggregation.NONE));
                }
            });
            if (!queries.isEmpty()) {
                DonAsynchron.withCallback(tsService.findAll(subscription.getTenantId(), subscription.getEntityId(), queries),
                        missedUpdates -> {
                            if (missedUpdates != null && !missedUpdates.isEmpty()) {
                                missedUpdates = missedUpdates.stream().filter(u -> u.getValue() != null).collect(Collectors.toList());
                                if (!missedUpdates.isEmpty()) {
                                    onTimeSeriesUpdate(subscription.getEntityId(), missedUpdates, ScCallback.EMPTY);
                                }
                            }
                        },
                        e -> log.error("Failed to fetch missed updates.", e),
                        tsCallBackExecutor);
            }
        }
    }

    private void cleanupStaleSessions() {
        subscriptionsBySessionId.forEach((sessionId, subscriptions) ->
                subscriptions.values()
                        .stream()
                        .findAny()
                        .ifPresent(subscription -> webSocketService.cleanupIfStale(subscription.getTenantId(), sessionId))
        );
    }

    private void handleRateLimitError(ScSubscription<?> subscription, WebSocketSessionRef sessionRef, String message) {
        String deduplicationKey = sessionRef.getSessionId() + message;
        if (!DeduplicationUtil.alreadyProcessed(deduplicationKey, TimeUnit.SECONDS.toMillis(15))) {
            log.info("{} {}", sessionRef, message);
            webSocketService.sendError(sessionRef, subscription.getSubscriptionId(), SubscriptionErrorCode.BAD_REQUEST, message);
        }
        throw new ScRateLimitsException(message);
    }

    private ScEntityUpdatesInfo getEntityUpdatesInfo(UUID entityId) {
        return entityUpdates.computeIfAbsent(entityId, id -> new ScEntityUpdatesInfo(0));
    }

}
