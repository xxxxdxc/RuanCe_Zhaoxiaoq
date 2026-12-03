// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.rpc;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.RpcId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.rpc.Rpc;
import com.sconnect.server.common.data.rpc.RpcStatus;
import com.sconnect.server.dao.entity.EntityDaoService;

public interface RpcService extends EntityDaoService {

    /**
     * Batched, non-blocking insert-if-absent. Persists the RPC only if no row with this id exists, so a
     * re-delivered command is a no-op rather than an upsert that resurrects or clobbers the existing row. The
     * row is written by the shared rpcId-striped batch queue, not by the calling thread.
     *
     * @return a future resolving to true if a row was inserted, false if a row with this id already existed
     */
    ListenableFuture<Boolean> createIfAbsentAsync(Rpc rpc);

    ListenableFuture<Boolean> updateAsync(Rpc rpc);

    void deleteRpc(TenantId tenantId, RpcId id);

    void deleteAllRpcByTenantId(TenantId tenantId);

    Rpc findById(TenantId tenantId, RpcId id);

    ListenableFuture<Rpc> findRpcByIdAsync(TenantId tenantId, RpcId id);

    PageData<Rpc> findAllByDeviceId(TenantId tenantId, DeviceId deviceId, PageLink pageLink);

    PageData<Rpc> findAllByDeviceIdAndStatus(TenantId tenantId, DeviceId deviceId, RpcStatus rpcStatus, PageLink pageLink);

    PageData<Rpc> findInFlightForReload(TenantId tenantId, DeviceId deviceId, PageLink pageLink);
}
