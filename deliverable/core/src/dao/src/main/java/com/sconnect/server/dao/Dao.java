// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edgequery.fields.EntityFields;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.util.ScPair;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface Dao<T> {

    List<T> find(TenantId tenantId);

    T findById(TenantId tenantId, UUID id);

    ListenableFuture<T> findByIdAsync(TenantId tenantId, UUID id);

    default List<EntityInfo> findEntityInfosByNamePrefix(TenantId tenantId, String name) {
        throw new UnsupportedOperationException();
    }

    boolean existsById(TenantId tenantId, UUID id);

    ListenableFuture<Boolean> existsByIdAsync(TenantId tenantId, UUID id);

    T save(TenantId tenantId, T t);

    T saveAndFlush(TenantId tenantId, T t);

    void removeById(TenantId tenantId, UUID id);

    void removeAllByIds(Collection<UUID> ids);

    List<UUID> findIdsByTenantIdAndIdOffset(TenantId tenantId, UUID idOffset, int limit);

    List<ScPair<UUID, UUID>> findIdsByTenantProfileIdAndIdOffsetAndExpired(UUID tenantProfileId, UUID idOffset, int limit, long ttl);

    default List<? extends EntityFields> findNextBatch(UUID id, int batchSize) {
        throw new UnsupportedOperationException();
    }

    default EntityType getEntityType() {
        return null;
    }

    long count();

}
