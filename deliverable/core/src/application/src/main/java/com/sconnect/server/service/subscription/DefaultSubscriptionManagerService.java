// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.subscription;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.alarm.AlarmInfo;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.kv.BaseAttributeKvEntry;
import com.sconnect.server.common.data.kv.BasicTsKvEntry;
import com.sconnect.server.common.data.kv.KvEntry;
import com.sconnect.server.common.data.kv.StringDataEntry;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.ScApplicationEventListener;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.discovery.event.OtherServiceShutdownEvent;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.log.LogStreamDispatcher;
import com.sconnect.server.service.subscription.ScEntityRemoteSubsInfo.ScEntitySubsUpdateInfo;
import com.sconnect.server.service.ws.notification.sub.NotificationUpdate;
import com.sconnect.server.service.ws.notification.sub.NotificationsSubscriptionUpdate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

@Slf4j
@ScCoreComponent
@Service
@RequiredArgsConstructor
public class DefaultSubscriptionManagerService extends ScApplicationEventListener<PartitionChangeEvent> implements SubscriptionManagerService {

    private final TopicService topicService;
    private final PartitionService partitionService;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScQueueProducerProvider producerProvider;
    private final ScLocalSubscriptionService localSubscriptionService;
    private final SubscriptionSchedulerComponent scheduler;
    private final List<SubEventObserver> subEventObservers;
    private final LogStreamDispatcher logStreamDispatcher;

    private final Lock subsLock = new ReentrantLock();
    private final ConcurrentMap<EntityId, ScEntityRemoteSubsInfo> entitySubscriptions = new ConcurrentHashMap<>();

    private final ConcurrentMap<EntityId, ScEntityUpdatesInfo> entityUpdates = new ConcurrentHashMap<>();

    private String serviceId;
    private Map<EntityType, List<SubEventObserver>> observersByEntityType = Map.of();
    private ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> toCoreNotificationsProducer;

    private long initTs;

    @PostConstruct
    public void initExecutor() {
        observersByEntityType = subEventObservers.stream().collect(Collectors.groupingBy(SubEventObserver::entityType));
        serviceId = serviceInfoProvider.getServiceId();
        initTs = System.currentTimeMillis();
        toCoreNotificationsProducer = producerProvider.getScCoreNotificationsMsgProducer();
        scheduler.scheduleWithFixedDelay(this::cleanupEntityUpdates, 1, 1, TimeUnit.HOURS);
    }

    @Override
    public void onSubEvent(String serviceId, ScEntitySubEvent event, ScCallback callback) {
        var tenantId = event.getTenantId();
        var entityId = event.getEntityId();
        log.trace("[{}][{}][{}] Processing subscription event {}", tenantId, entityId, serviceId, event);
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, tenantId, entityId);
        if (tpi.isMyPartition()) {
            ScEntitySubsUpdateInfo subsUpdInfo = addOrRemoveEntitySubEvent(serviceId, event);
            for (SubEventObserver o : observersByEntityType.getOrDefault(entityId.getEntityType(), List.of())) {
                o.onSubEvent(event, subsUpdInfo, () -> findCommittedSubsInfo(entityId));
            }
            callback.onSuccess();
            if (event.hasTsOrAttrSub()) {
                sendSubEventCallback(tenantId, serviceId, entityId, event.getSeqNumber());
            }
        } else {
            log.warn("[{}][{}][{}] Event belongs to external partition. Probably re-balancing is in progress. Topic: {}"
                    , tenantId, entityId, serviceId, tpi.getFullTopicName());
            callback.onFailure(new RuntimeException("Entity belongs to external partition " + tpi.getFullTopicName() + "!"));
        }
    }

    private ScEntityRemoteSubsInfo findCommittedSubsInfo(EntityId entityId) {
        subsLock.lock();
        try {
            return entitySubscriptions.get(entityId);
        } finally {
            subsLock.unlock();
        }
    }

    private ScEntitySubsUpdateInfo addOrRemoveEntitySubEvent(String serviceId, ScEntitySubEvent event) {
        subsLock.lock();
        try {
            EntityId entityId = event.getEntityId();
            var entitySubs = entitySubscriptions.computeIfAbsent(entityId, _ -> initEntityRemoteSubsInfo(event));
            var entitySubsInfo = entitySubs.updateAndCheckIsEmpty(serviceId, event);
            if (entitySubsInfo.isEmpty()) {
                entitySubscriptions.remove(entityId);
            }
            return entitySubsInfo;
        } finally {
            subsLock.unlock();
        }
    }

    private ScEntityRemoteSubsInfo initEntityRemoteSubsInfo(ScEntitySubEvent event) {
        EntityId entityId = event.getEntityId();
        for (SubEventObserver o : observersByEntityType.getOrDefault(entityId.getEntityType(), List.of())) {
            return o.createSubsInfo(event.getTenantId(), entityId);
        }
        return new ScEntityRemoteSubsInfo(event.getTenantId(), entityId);
    }

    @Override
    @EventListener(OtherServiceShutdownEvent.class)
    public void onApplicationEvent(OtherServiceShutdownEvent event) {
        if (event.getServiceTypes() != null && event.getServiceTypes().contains(ServiceType.SC_CORE)) {
            List<Runnable> notifications = new ArrayList<>();
            subsLock.lock();
            try {
                int sizeBeforeCleanup = entitySubscriptions.size();
                entitySubscriptions.entrySet().removeIf(kv -> {
                    ScEntityRemoteSubsInfo subsInfo = kv.getValue();
                    ScEntitySubsUpdateInfo updInfo = subsInfo.removeAndGetUpdateInfo(event.getServiceId());
                    if (updInfo == null) {
                        return false;
                    }
                    EntityId entityId = kv.getKey();
                    for (SubEventObserver o : observersByEntityType.getOrDefault(entityId.getEntityType(), List.of())) {
                        notifications.add(() -> o.onSubsRemoved(subsInfo.getTenantId(), entityId, updInfo,
                                () -> findCommittedSubsInfo(entityId)));
                    }
                    return updInfo.isEmpty();
                });
                log.info("[{}][{}] Removed {} entity subscription records due to server shutdown.", serviceId, event.getServiceId(), entitySubscriptions.size() - sizeBeforeCleanup);
            } finally {
                subsLock.unlock();
            }
            notifications.forEach(Runnable::run);
        }
    }

    private void sendSubEventCallback(TenantId tenantId, String targetId, EntityId entityId, int seqNumber) {
        var update = getEntityUpdatesInfo(entityId);
        if (serviceId.equals(targetId)) {
            localSubscriptionService.onSubEventCallback(tenantId, entityId, seqNumber, update, ScCallback.EMPTY);
        } else {
            sendCoreNotification(targetId, entityId, ScSubscriptionUtils.toProto(tenantId, entityId.getId(), seqNumber, update));
        }
    }

    @Override
    protected void onScApplicationEvent(PartitionChangeEvent partitionChangeEvent) {
        if (ServiceType.SC_CORE.equals(partitionChangeEvent.getServiceType())) {
            entitySubscriptions.values().removeIf(sub ->
                    !partitionService.isMyPartition(ServiceType.SC_CORE, sub.getTenantId(), sub.getEntityId()));
        }
    }

    @Override
    public void onTimeSeriesUpdate(TenantId tenantId, EntityId entityId, List<TsKvEntry> ts, ScCallback callback) {
        onTimeSeriesUpdate(entityId, ts);
        callback.onSuccess();
    }

    @Override
    public void onTimeSeriesDelete(TenantId tenantId, EntityId entityId, List<String> keys, ScCallback callback) {
        onTimeSeriesUpdate(entityId,
                keys.stream().map(key -> new BasicTsKvEntry(0, new StringDataEntry(key, ""))).collect(Collectors.toList()));
        callback.onSuccess();
    }

    private void onTimeSeriesUpdate(EntityId entityId, List<TsKvEntry> update) {
        getEntityUpdatesInfo(entityId).timeSeriesUpdateTs = System.currentTimeMillis();
        ScEntityRemoteSubsInfo subInfo = entitySubscriptions.get(entityId);
        if (subInfo != null) {
            log.trace("[{}] Handling time-series update: {}", entityId, update);
            subInfo.getSubs().forEach((serviceId, sub) -> {
                if (sub.tsAllKeys) {
                    onTimeSeriesUpdate(serviceId, entityId, update);
                } else if (sub.tsKeys != null) {
                    List<TsKvEntry> tmp = getSubList(update, sub.tsKeys);
                    if (tmp != null) {
                        onTimeSeriesUpdate(serviceId, entityId, tmp);
                    }
                }
            });
        } else {
            log.trace("[{}] No time-series subscriptions for entity.", entityId);
        }
    }

    private void onTimeSeriesUpdate(String targetId, EntityId entityId, List<TsKvEntry> update) {
        if (serviceId.equals(targetId)) {
            localSubscriptionService.onTimeSeriesUpdate(entityId, update, ScCallback.EMPTY);
        } else {
            sendCoreNotification(targetId, entityId, ScSubscriptionUtils.toProto(entityId, update));
        }
    }

    @Override
    public void onLogStreamUpdate(TenantId tenantId, EntityId entityId, long latestSeq, ScCallback callback) {
        Set<String> targets;
        subsLock.lock();
        try {
            ScEntityRemoteSubsInfo subInfo = entitySubscriptions.get(entityId);
            if (subInfo == null) {
                log.trace("[{}] No subscriptions for log stream update.", entityId);
                callback.onSuccess();
                return;
            }
            targets = subInfo.getSubs().entrySet().stream()
                    .filter(e -> e.getValue().isLogs())
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toSet());
        } finally {
            subsLock.unlock();
        }
        log.trace("[{}] Handling log stream update: latestSeq={}", entityId, latestSeq);
        for (String targetId : targets) {
            if (serviceId.equals(targetId)) {
                logStreamDispatcher.onWatermark(tenantId, entityId, latestSeq, ScCallback.EMPTY);
            } else {
                sendCoreNotification(targetId, entityId, ScSubscriptionUtils.toLogStreamUpdateProtoNf(tenantId, entityId, latestSeq));
            }
        }
        callback.onSuccess();
    }

    @Override
    public void onAttributesUpdate(TenantId tenantId, EntityId entityId, String scope, List<AttributeKvEntry> attributes, ScCallback callback) {
        getEntityUpdatesInfo(entityId).attributesUpdateTs = System.currentTimeMillis();
        processAttributesUpdate(entityId, scope, attributes);
        callback.onSuccess();
    }

    @Override
    public void onAttributesDelete(TenantId tenantId, EntityId entityId, String scope, List<String> keys, ScCallback callback) {
        try {
            List<AttributeKvEntry> deletedEntries = keys.stream()
                    .<AttributeKvEntry>map(key -> new BaseAttributeKvEntry(0L, new StringDataEntry(key, "")))
                    .toList();
            processAttributesUpdate(entityId, scope, deletedEntries);
        } catch (Exception e) {
            callback.onFailure(e);
            return;
        }
        callback.onSuccess();
    }

    private void processAttributesUpdate(EntityId entityId, String scope, List<AttributeKvEntry> update) {
        ScEntityRemoteSubsInfo subInfo = entitySubscriptions.get(entityId);
        if (subInfo != null) {
            log.trace("[{}] Handling attributes update: {}", entityId, update);
            subInfo.getSubs().forEach((serviceId, sub) -> {
                if (sub.attrAllKeys) {
                    processAttributesUpdate(serviceId, entityId, scope, update);
                } else if (sub.attrKeys != null) {
                    List<AttributeKvEntry> tmp = getSubList(update, sub.attrKeys);
                    if (tmp != null) {
                        processAttributesUpdate(serviceId, entityId, scope, tmp);
                    }
                }
            });
        } else {
            log.trace("[{}] No attributes subscriptions for entity.", entityId);
        }
    }

    private void processAttributesUpdate(String targetId, EntityId entityId, String scope, List<AttributeKvEntry> update) {
        List<TsKvEntry> tsKvEntryList = update.stream().map(attr -> new BasicTsKvEntry(attr.getLastUpdateTs(), attr)).collect(Collectors.toList());
        if (serviceId.equals(targetId)) {
            localSubscriptionService.onAttributesUpdate(entityId, scope, tsKvEntryList, ScCallback.EMPTY);
        } else {
            sendCoreNotification(targetId, entityId, ScSubscriptionUtils.toProto(scope, entityId, tsKvEntryList));
        }
    }

    @Override
    public void onAlarmUpdate(TenantId tenantId, EntityId entityId, AlarmInfo alarm, ScCallback callback) {
        onAlarmSubUpdate(tenantId, entityId, alarm, false, callback);
    }

    @Override
    public void onAlarmDeleted(TenantId tenantId, EntityId entityId, AlarmInfo alarm, ScCallback callback) {
        onAlarmSubUpdate(tenantId, entityId, alarm, true, callback);
    }

    private void onAlarmSubUpdate(TenantId tenantId, EntityId entityId, AlarmInfo alarm, boolean deleted, ScCallback callback) {
        ScEntityRemoteSubsInfo subInfo = entitySubscriptions.get(entityId);
        if (subInfo != null) {
            log.trace("[{}][{}] Handling alarm update {}: {}", tenantId, entityId, alarm, deleted);
            for (Map.Entry<String, ScSubscriptionsInfo> entry : subInfo.getSubs().entrySet()) {
                if (entry.getValue().alarms) {
                    onAlarmSubUpdate(entry.getKey(), entityId, alarm, deleted);
                }
            }
        }
        callback.onSuccess();
    }

    private void onAlarmSubUpdate(String targetServiceId, EntityId entityId, AlarmInfo alarm, boolean deleted) {
        if (alarm == null) {
            log.warn("[{}] empty alarm update!", entityId);
            return;
        }
        if (serviceId.equals(targetServiceId)) {
            log.trace("[{}] Forwarding to local service: {} deleted: {}", entityId, alarm, deleted);
            localSubscriptionService.onAlarmUpdate(entityId, alarm, deleted, ScCallback.EMPTY);
        } else {
            sendCoreNotification(targetServiceId, entityId,
                    ScSubscriptionUtils.toAlarmSubUpdateToProto(entityId, alarm, deleted));
        }
    }

    private void sendCoreNotification(String targetServiceId, EntityId entityId, ToCoreNotificationMsg msg) {
        log.trace("[{}] Forwarding to remote service [{}]: {}", entityId, targetServiceId, msg);
        TopicPartitionInfo tpi = topicService.getNotificationsTopic(ServiceType.SC_CORE, targetServiceId);
        ScProtoQueueMsg<ToCoreNotificationMsg> queueMsg = new ScProtoQueueMsg<>(entityId.getId(), msg);
        toCoreNotificationsProducer.send(tpi, queueMsg, null);
    }

    @Override
    public void onNotificationUpdate(TenantId tenantId, UserId entityId, NotificationUpdate notificationUpdate, ScCallback callback) {
        ScEntityRemoteSubsInfo subInfo = entitySubscriptions.get(entityId);
        if (subInfo != null) {
            NotificationsSubscriptionUpdate subscriptionUpdate = new NotificationsSubscriptionUpdate(notificationUpdate);
            log.trace("[{}][{}] Handling notificationUpdate for user {}", tenantId, entityId, notificationUpdate);
            for (Map.Entry<String, ScSubscriptionsInfo> entry : subInfo.getSubs().entrySet()) {
                if (entry.getValue().notifications) {
                    onNotificationsSubUpdate(entry.getKey(), entityId, subscriptionUpdate);
                }
            }
        }
        callback.onSuccess();
    }

    private void onNotificationsSubUpdate(String targetServiceId, EntityId entityId, NotificationsSubscriptionUpdate subscriptionUpdate) {
        if (serviceId.equals(targetServiceId)) {
            log.trace("[{}] Forwarding to local service: {}", entityId, subscriptionUpdate);
            localSubscriptionService.onNotificationUpdate(entityId, subscriptionUpdate, ScCallback.EMPTY);
        } else {
            sendCoreNotification(targetServiceId, entityId,
                    ScSubscriptionUtils.notificationsSubUpdateToProto(entityId, subscriptionUpdate));
        }
    }

    private static <T extends KvEntry> List<T> getSubList(List<T> ts, Set<String> keys) {
        List<T> update = null;
        for (T entry : ts) {
            if (keys.contains(entry.getKey())) {
                if (update == null) {
                    update = new ArrayList<>(ts.size());
                }
                update.add(entry);
            }
        }
        return update;
    }

    private ScEntityUpdatesInfo getEntityUpdatesInfo(EntityId entityId) {
        return entityUpdates.computeIfAbsent(entityId, id -> new ScEntityUpdatesInfo(initTs));
    }

    private void cleanupEntityUpdates() {
        initTs = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(1);
        int sizeBeforeCleanup = entityUpdates.size();
        entityUpdates.entrySet().removeIf(kv -> {
            var v = kv.getValue();
            return initTs > v.attributesUpdateTs && initTs > v.timeSeriesUpdateTs;
        });
        log.info("Removed {} old entity update records.", entityUpdates.size() - sizeBeforeCleanup);
    }

}
