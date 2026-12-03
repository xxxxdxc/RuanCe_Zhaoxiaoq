// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edgequery;

import com.google.protobuf.ByteString;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.EdgeQueryEventType;
import com.sconnect.server.common.data.edgequery.EdgeQueryObject;
import com.sconnect.server.common.data.edgequery.EdgeQueryState;
import com.sconnect.server.common.data.edgequery.EdgeQueryState.EdgeQueryApiMode;
import com.sconnect.server.common.data.edgequery.EdgeQueryState.EdgeQuerySyncStatus;
import com.sconnect.server.common.data.edgequery.EdgeQuerySyncRequest;
import com.sconnect.server.common.data.edgequery.Entity;
import com.sconnect.server.common.data.edgequery.ToCoreEdgeQueryMsg;
import com.sconnect.server.common.data.edgequery.ToCoreEdgeQueryRequest;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.BaseAttributeKvEntry;
import com.sconnect.server.common.data.kv.JsonDataEntry;
import com.sconnect.server.common.data.kv.KvEntry;
import com.sconnect.server.common.data.ota.DeviceGroupOtaPackage;
import com.sconnect.server.common.msg.edgequery.EdgeQueryApiService;
import com.sconnect.server.common.msg.edgequery.EdgeQueryService;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.sql.citus.CitusSettings;
import com.sconnect.server.edgequery.processor.EdgeQueryProducer;
import com.sconnect.server.edgequery.state.EdgeQueryPartitionService;
import com.sconnect.server.edgequery.util.DefaultEdgeQueryMapper;
import com.sconnect.server.edgequery.util.EdgeQueryMapper;
import com.sconnect.server.gen.transport.TransportProtos.EdgeQueryEventMsg;
import com.sconnect.server.gen.transport.TransportProtos.ServiceInfo;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryCoreServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.discovery.DiscoveryService;
import com.sconnect.server.queue.discovery.HashPartitionService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.environment.DistributedLock;
import com.sconnect.server.queue.environment.DistributedLockService;
import com.sconnect.server.queue.provider.EdgeQueryClientQueueFactory;
import com.sconnect.server.queue.util.AfterStartUp;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(value = "queue.edgeQuery.sync.enabled", havingValue = "true")
public class DefaultEdgeQueryService implements EdgeQueryService {

    private final EdgeQueryClientQueueFactory queueFactory;
    private final EdgeQueryMapper edgeQueryMapper;
    private final EdgeQuerySyncService edgeQuerySyncService;
    private final EdgeQueryApiService edgeQueryApiService;
    private final DistributedLockService distributedLockService;
    private final AttributesService attributesService;
    private final EdgeQueryPartitionService edgeQueryPartitionService;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final DiscoveryService discoveryService;
    private final CitusSettings citusSettings;
    @Autowired @Lazy
    private ScClusterService clusterService;
    @Autowired @Lazy
    private HashPartitionService hashPartitionService;

    @Value("${queue.edgeQuery.api.auto_enable:true}")
    private boolean autoEnableApi;
    @Value("${queue.edgeQuery.readiness_check_interval:60000}")
    private int edgeQueryReadinessCheckInterval;

    private EdgeQueryProducer eventsProducer;
    private ExecutorService executor;
    private ScheduledExecutorService scheduler;
    private DistributedLock syncLock;

    @Getter
    private EdgeQueryState state;

    @PostConstruct
    private void init() {
        executor = SconnectExecutors.newWorkStealingPool(12, getClass());
        scheduler = SconnectExecutors.newSingleThreadScheduledExecutor("edgeQuery-check");
        eventsProducer = EdgeQueryProducer.builder()
                .producer(queueFactory.createEdgeQueryEventsProducer())
                .partitionService(edgeQueryPartitionService)
                .build();
        syncLock = distributedLockService.getLock("edgeQuery_sync");
        state = new EdgeQueryState();
    }

    @AfterStartUp(order = AfterStartUp.REGULAR_SERVICE)
    public void onStartUp() {
        if (!serviceInfoProvider.isService(ServiceType.SC_CORE)) {
            return;
        }
        if (edgeQueryApiService.isSupported()) {
            scheduler.scheduleWithFixedDelay(() -> {
                if (!hashPartitionService.isSystemPartitionMine(ServiceType.SC_CORE)) {
                    return;
                }

                List<ServiceInfo> servers = new ArrayList<>(discoveryService.getOtherServers());
                servers.add(serviceInfoProvider.getServiceInfo());

                List<ServiceInfo> readyEdgeQueryServers = servers.stream()
                        .filter(serviceInfo -> serviceInfo.getServiceTypesList().contains(ServiceType.EDGEQUERY.name()))
                        .filter(ServiceInfo::getReady)
                        .toList();
                boolean changed = state.updateEdgeQueryReady(!readyEdgeQueryServers.isEmpty());
                if (changed) {
                    broadcastEdgeQueryReady(state.getEdgeQueryReady());
                }
            }, 0, edgeQueryReadinessCheckInterval, TimeUnit.MILLISECONDS);
        }

        executor.submit(() -> {
            try {
                EdgeQuerySyncState syncState = getSyncState();
                if (edgeQuerySyncService.isSyncNeeded() || syncState == null) {
                    requestEdgeQuerySync(new EdgeQuerySyncRequest());
                } else if (syncState.getStatus() != EdgeQuerySyncStatus.FINISHED) {
                    requestEdgeQuerySync(new EdgeQuerySyncRequest(syncState.getObjectTypes()));
                } else {
                    // only if topic/RocksDB is not empty and sync is finished
                    onSyncStatusUpdate(EdgeQuerySyncStatus.FINISHED);
                }
            } catch (Throwable e) {
                log.error("Failed to start EDGEQUERY service", e);
            }
        });
    }

    private void requestEdgeQuerySync(EdgeQuerySyncRequest syncRequest) {
        if (hashPartitionService.isSystemPartitionMine(ServiceType.SC_CORE)) {
            processSystemRequest(ToCoreEdgeQueryRequest.builder()
                    .syncRequest(syncRequest)
                    .build());
        }
    }

    @Override
    public void processSystemRequest(ToCoreEdgeQueryRequest request) {
        log.info("Processing system request {}", request);
        if (request.getSyncRequest() != null) {
            saveSyncState(EdgeQuerySyncStatus.REQUESTED, request.getSyncRequest().getObjectTypes());
        }
        broadcast(ToCoreEdgeQueryMsg.builder()
                .syncRequest(request.getSyncRequest())
                .apiEnabled(request.getApiEnabled())
                .build());
    }

    @Override
    public void processSystemMsg(ToCoreEdgeQueryMsg msg) {
        executor.submit(() -> {
            log.info("Processing system msg {}", msg);
            try {
                if (msg.getApiEnabled() != null) {
                    if (msg.getApiEnabled()) {
                        state.setApiMode(EdgeQueryApiMode.ENABLED);
                    } else {
                        state.setApiMode(EdgeQueryApiMode.DISABLED);
                    }
                    log.info("New state: {}", state);
                }
                if (msg.getEdgeQueryReady() != null) {
                    onEdgeQueryReady(msg.getEdgeQueryReady());
                }
                if (msg.getSyncStatus() != null) {
                    onSyncStatusUpdate(msg.getSyncStatus());
                }

                EdgeQuerySyncRequest syncRequest = msg.getSyncRequest();
                if (syncRequest != null) {
                    syncLock.lock();
                    try {
                        EdgeQuerySyncState syncState = getSyncState();
                        if (syncState != null) {
                            EdgeQuerySyncStatus status = syncState.getStatus();
                            if (status == EdgeQuerySyncStatus.FINISHED || status == EdgeQuerySyncStatus.FAILED) {
                                log.info("EDGEQUERY sync is already " + status + ", ignoring the msg");
                                return;
                            }
                        }
                        saveSyncState(EdgeQuerySyncStatus.STARTED, syncRequest.getObjectTypes());

                        edgeQuerySyncService.sync(syncRequest);

                        saveSyncState(EdgeQuerySyncStatus.FINISHED);
                        broadcastSyncStatusUpdate(EdgeQuerySyncStatus.FINISHED);
                    } catch (Exception e) {
                        log.error("Failed to complete sync", e);
                        saveSyncState(EdgeQuerySyncStatus.FAILED, syncRequest.getObjectTypes());
                        broadcastSyncStatusUpdate(EdgeQuerySyncStatus.FAILED);
                    } finally {
                        syncLock.unlock();
                    }
                }
            } catch (Throwable e) {
                log.error("Failed to process msg {}", msg, e);
            }
        });
    }

    private void broadcastEdgeQueryReady(boolean ready) {
        broadcast(ToCoreEdgeQueryMsg.builder()
                .edgeQueryReady(ready)
                .build());
    }

    private void onEdgeQueryReady(boolean ready) {
        state.updateEdgeQueryReady(ready);
        checkState();
    }

    private void broadcastSyncStatusUpdate(EdgeQuerySyncStatus status) {
        broadcast(ToCoreEdgeQueryMsg.builder()
                .syncStatus(status)
                .build());
    }

    private void onSyncStatusUpdate(EdgeQuerySyncStatus status) {
        state.setSyncStatus(status);
        checkState();
    }

    private void checkState() {
        if (!edgeQueryApiService.isSupported()) {
            log.info("New state: {}. EDGEQUERY API not supported", state);
            return;
        }

        if (state.isApiReady()) {
            if (autoEnableApi) {
                if (state.getApiMode() == null || state.getApiMode() == EdgeQueryApiMode.AUTO_DISABLED) {
                    state.setApiMode(EdgeQueryApiMode.AUTO_ENABLED);
                    log.info("New state: {}. Auto-enabled EDGEQUERY API", state);
                } else {
                    log.info("New state: {}. API mode left as is", state);
                }
            } else {
                log.info("New state: {}. API auto-enabling is disabled", state);
            }
        } else {
            if (state.isApiEnabled()) {
                state.setApiMode(EdgeQueryApiMode.AUTO_DISABLED);
                log.info("New state: {}. Disabled EDGEQUERY API", state);
            } else {
                log.info("New state: {}. API left disabled", state);
            }
        }
    }

    @Override
    public boolean isApiEnabled() {
        return state.isApiEnabled();
    }

    @Override
    public void onUpdate(TenantId tenantId, EntityId entityId, Object entity) {
        EntityType entityType = entityId.getEntityType();
        ObjectType objectType = ObjectType.fromEntityType(entityType);
        if (ignoreEvent(tenantId, entity, objectType)) {
            log.trace("[{}][{}] Ignoring update event, type {} not supported", tenantId, entityId, entityType);
            return;
        }
        onUpdate(tenantId, objectType, DefaultEdgeQueryMapper.toEntity(entityType, entity));
    }

    @Override
    public void onUpdate(TenantId tenantId, ObjectType objectType, EdgeQueryObject object) {
        processEvent(tenantId, objectType, EdgeQueryEventType.UPDATED, object);
    }

    @Override
    public void onDelete(TenantId tenantId, EntityId entityId, Object entity) {
        EntityType entityType = entityId.getEntityType();
        ObjectType objectType = ObjectType.fromEntityType(entityType);
        if (ignoreEvent(tenantId, entity, objectType)) {
            log.trace("[{}][{}] Ignoring deletion event, type {} not supported", tenantId, entityId, entityType);
            return;
        }
        onDelete(tenantId, objectType, new Entity(entityType, entityId.getId(), Long.MAX_VALUE));
    }

    private boolean ignoreEvent(TenantId tenantId, Object entity, ObjectType objectType) {
        return !isEdgeQueryType(tenantId, objectType) || entity instanceof DeviceGroupOtaPackage;
    }

    @Override
    public void onDelete(TenantId tenantId, ObjectType objectType, EdgeQueryObject object) {
        processEvent(tenantId, objectType, EdgeQueryEventType.DELETED, object);
    }

    protected void processEvent(TenantId tenantId, ObjectType objectType, EdgeQueryEventType eventType, EdgeQueryObject object) {
        executor.submit(() -> {
            try {
                String key = object.stringKey();
                Long version = object.version();
                EdgeQueryEventMsg.Builder eventMsg = EdgeQueryEventMsg.newBuilder()
                        .setObjectType(objectType.name())
                        .setData(ByteString.copyFrom(edgeQueryMapper.serialize(object)))
                        .setEventType(eventType.name());
                if (version != null) {
                    eventMsg.setVersion(version);
                }
                // On Citus, per-row versions restart at 1 when a deleted row is re-created, so a DELETED event must
                // tell EDGEQUERY to drop the delete tombstone (otherwise the re-create at a lower version would be rejected
                // as stale). Read from CitusSettings so this fact has a single binding point.
                if (eventType == EdgeQueryEventType.DELETED && citusSettings.isEnabled()) {
                    eventMsg.setVersionsResetOnDelete(true);
                }
                eventsProducer.send(tenantId, objectType, key, ToEdgeQueryMsg.newBuilder()
                        .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                        .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                        .setTs(System.currentTimeMillis())
                        .setEventMsg(eventMsg)
                        .build());
            } catch (Throwable e) {
                log.error("[{}] Failed to push {} event for {} {}", tenantId, eventType, objectType, object, e);
            }
        });
    }

    private boolean isEdgeQueryType(TenantId tenantId, ObjectType objectType) {
        if (objectType == null) {
            return false;
        }
        if (!tenantId.isSysTenantId()) {
            return ObjectType.edgeQueryTypes.contains(objectType);
        } else {
            return ObjectType.edgeQuerySystemTypes.contains(objectType);
        }
    }

    private void broadcast(ToCoreEdgeQueryMsg msg) {
        clusterService.broadcastToCore(ToCoreNotificationMsg.newBuilder()
                .setToEdgeQueryCoreServiceMsg(ToEdgeQueryCoreServiceMsg.newBuilder()
                        .setValue(ByteString.copyFrom(JacksonUtil.writeValueAsBytes(msg))))
                .build());
    }

    @SneakyThrows
    private EdgeQuerySyncState getSyncState() {
        EdgeQuerySyncState state = attributesService.find(TenantId.SYS_TENANT_ID, TenantId.SYS_TENANT_ID, AttributeScope.SERVER_SCOPE, "edgeQuerySyncState").get(30, TimeUnit.SECONDS)
                .flatMap(KvEntry::getJsonValue)
                .map(value -> JacksonUtil.fromString(value, EdgeQuerySyncState.class))
                .orElse(null);
        log.info("EDGEQUERY sync state: {}", state);
        return state;
    }

    @SneakyThrows
    private void saveSyncState(EdgeQuerySyncStatus status) {
        saveSyncState(status, null);
    }

    @SneakyThrows
    private void saveSyncState(EdgeQuerySyncStatus status, Set<ObjectType> objectTypes) {
        EdgeQuerySyncState state = new EdgeQuerySyncState(status, objectTypes);
        log.info("New EDGEQUERY sync state: {}", state);
        attributesService.save(TenantId.SYS_TENANT_ID, TenantId.SYS_TENANT_ID, AttributeScope.SERVER_SCOPE, new BaseAttributeKvEntry(
                new JsonDataEntry("edgeQuerySyncState", JacksonUtil.toString(state)),
                System.currentTimeMillis())).get(30, TimeUnit.SECONDS);
    }

    @PreDestroy
    private void stop() {
        executor.shutdown();
        scheduler.shutdownNow();
        eventsProducer.stop();
    }

}
