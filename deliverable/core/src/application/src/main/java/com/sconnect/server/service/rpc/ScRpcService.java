// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.rpc;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.ListenableFuture;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.DonAsynchron;
import com.sconnect.common.util.HashPartitioner;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.RpcId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.rpc.Rpc;
import com.sconnect.server.common.data.rpc.RpcStatus;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.msg.rpc.RpcPersistResult;
import com.sconnect.server.dao.edge.EdgeEventService;
import com.sconnect.server.dao.edge.EdgeService;
import com.sconnect.server.dao.edge.EdgeSynchronizationManager;
import com.sconnect.server.dao.rpc.RpcService;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

@ScCoreComponent
@Service
@Slf4j
public class ScRpcService {
    private final RpcService rpcService;
    private final ScClusterService scClusterService;

    // Striped by rpcId so one command's lifecycle events keep their order (RPC_QUEUED before RPC_DELIVERED).
    private final ExecutorService[] ruleEngineCallbackExecutors;
    // Separate pool, so a stalled rule engine publish never holds up a device send.
    private final ExecutorService deviceActorCallbackExecutor;

    @Autowired
    private EdgeService edgeService;
    @Autowired
    private EdgeEventService edgeEventService;
    @Autowired
    private EdgeSynchronizationManager edgeSynchronizationManager;

    public ScRpcService(RpcService rpcService, ScClusterService scClusterService,
                        @Value("${sql.rpc.rule_engine_callback_threads:3}") int ruleEngineCallbackThreads,
                        @Value("${sql.rpc.device_actor_callback_threads:3}") int deviceActorCallbackThreads) {
        if (ruleEngineCallbackThreads < 1) {
            throw new IllegalArgumentException("sql.rpc.rule_engine_callback_threads must be >= 1, but was " + ruleEngineCallbackThreads);
        }
        if (deviceActorCallbackThreads < 1) {
            throw new IllegalArgumentException("sql.rpc.device_actor_callback_threads must be >= 1, but was " + deviceActorCallbackThreads);
        }
        this.rpcService = rpcService;
        this.scClusterService = scClusterService;
        this.ruleEngineCallbackExecutors = new ExecutorService[ruleEngineCallbackThreads];
        for (int i = 0; i < ruleEngineCallbackThreads; i++) {
            ruleEngineCallbackExecutors[i] = Executors.newSingleThreadExecutor(
                    SconnectThreadFactory.forName("rpc-rule-engine-callback-" + i));
        }
        this.deviceActorCallbackExecutor = Executors.newFixedThreadPool(deviceActorCallbackThreads,
                SconnectThreadFactory.forName("rpc-device-actor-callback"));
    }

    @PreDestroy
    private void destroy() {
        for (ExecutorService executor : ruleEngineCallbackExecutors) {
            executor.shutdownNow();
        }
        deviceActorCallbackExecutor.shutdownNow();
    }

    /**
     * Enqueues the create onto the batched write queue and resumes the caller once the row's fate is known.
     * The result is reported exactly once, on the actor-resume pool.
     */
    public void createIfAbsent(TenantId tenantId, Rpc rpc, Consumer<RpcPersistResult> onPersistResult) {
        ListenableFuture<Boolean> future = rpcService.createIfAbsentAsync(rpc);
        // Attached before the resume, so RPC_QUEUED reaches the stripe ahead of any status event the resumed
        // actor can cause.
        notifyRuleEngineWhenPersisted(tenantId, rpc, future, "a row for this RPC already existed");
        DonAsynchron.withCallback(future,
                inserted -> onPersistResult.accept(Boolean.TRUE.equals(inserted)
                        ? RpcPersistResult.INSERTED : RpcPersistResult.DUPLICATE),
                t -> onPersistResult.accept(RpcPersistResult.FAILED), // logged by the callback above, same future
                deviceActorCallbackExecutor);
    }

    public void update(TenantId tenantId, Rpc rpc) {
        notifyRuleEngineWhenPersisted(tenantId, rpc, rpcService.updateAsync(rpc),
                "RPC row is not updatable (already terminal or removed)");
    }

    /** {@code skipReason} explains the case where the write completed without changing a row. */
    private void notifyRuleEngineWhenPersisted(TenantId tenantId, Rpc rpc, ListenableFuture<Boolean> future, String skipReason) {
        DonAsynchron.withCallback(future,
                persisted -> {
                    if (Boolean.TRUE.equals(persisted)) {
                        pushRpcMsgToRuleEngine(tenantId, rpc);
                    } else {
                        log.debug("[{}][{}][{}] Skipping rule engine notification for status [{}] - {}",
                                tenantId, rpc.getDeviceId(), rpc.getId(), rpc.getStatus(), skipReason);
                    }
                },
                t -> log.error("[{}][{}][{}] Failed to persist RPC with status [{}]",
                        tenantId, rpc.getDeviceId(), rpc.getId(), rpc.getStatus(), t),
                ruleEngineCallbackExecutorFor(rpc.getUuidId()));
    }

    private Executor ruleEngineCallbackExecutorFor(UUID rpcId) {
        return ruleEngineCallbackExecutors[HashPartitioner.resolvePartition(rpcId.hashCode(), ruleEngineCallbackExecutors.length)];
    }

    private void pushRpcMsgToRuleEngine(TenantId tenantId, Rpc rpc) {
        try {
            ScMsg msg = ScMsg.newMsg()
                    .type(ScMsgType.valueOf("RPC_" + rpc.getStatus().name()))
                    .originator(rpc.getDeviceId())
                    .copyMetaData(ScMsgMetaData.EMPTY)
                    .data(JacksonUtil.toString(rpc))
                    .build();
            scClusterService.pushMsgToRuleEngine(tenantId, rpc.getDeviceId(), msg, null);
        } catch (Throwable t) {
            log.error("[{}][{}][{}] Failed to push RPC with status [{}] to rule engine",
                    tenantId, rpc.getDeviceId(), rpc.getId(), rpc.getStatus(), t);
        }
    }

    public PageData<Rpc> findInFlightForReload(TenantId tenantId, DeviceId deviceId, PageLink pageLink) {
        return rpcService.findInFlightForReload(tenantId, deviceId, pageLink);
    }

    public Rpc findRpcById(TenantId tenantId, RpcId rpcId) {
        return rpcService.findById(tenantId, rpcId);
    }

    /**
     * The only edge-aware RPC delete: propagates the delete to related edges (Cloud -> Edge) for ANY status.
     * Other delete paths (RpcService.deleteRpc, TTL clean-up) intentionally do not sync, so each side expires its own copies.
     */
    public void deleteRpc(TenantId tenantId, Rpc rpc) {
        rpcService.deleteRpc(tenantId, rpc.getId());
        // skipped when the delete originated from an edge (edge-sync context) so it is not echoed back
        if (edgeSynchronizationManager.getEdgeId().get() == null) {
            pushRpcDeleteToEdges(tenantId, rpc);
        }
    }

    private void pushRpcDeleteToEdges(TenantId tenantId, Rpc rpc) {
        List<EdgeId> relatedEdgeIds = edgeService.findAllRelatedEdgeIds(tenantId, rpc.getDeviceId());
        if (relatedEdgeIds == null || relatedEdgeIds.isEmpty()) {
            return;
        }
        ObjectNode body = JacksonUtil.newObjectNode();
        body.put("requestUUID", rpc.getId().getId().toString());
        body.put("rpcStatus", RpcStatus.DELETED.name());
        for (EdgeId edgeId : relatedEdgeIds) {
            // persisted (not high-priority) so the delete is replayed when the edge reconnects
            EdgeEvent edgeEvent = EdgeUtils.constructEdgeEvent(tenantId, edgeId, EdgeEventType.DEVICE,
                    EdgeEventActionType.RPC_CALL, rpc.getDeviceId(), body);
            edgeEventService.saveAsync(edgeEvent);
        }
    }

}
