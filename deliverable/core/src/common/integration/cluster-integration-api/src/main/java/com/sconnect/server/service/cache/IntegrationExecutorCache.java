// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.cache;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.HasName;
import com.sconnect.server.gen.integration.IntegrationInfoProto;
import com.sconnect.server.service.data.EntityCacheKey;
import com.sconnect.server.service.data.EntityUplinkData;

import java.util.UUID;

public interface IntegrationExecutorCache<Entity extends HasName> {

    default ListenableFuture<Entity> getProfile(UUID id, EntityCacheKey key) {
        return Futures.immediateFuture(null);
    }

    default ListenableFuture<Entity> getEntity(IntegrationInfoProto proto, EntityUplinkData entityUplinkData) {
        return Futures.immediateFuture(null);
    }

    void put(EntityCacheKey key, Entity entity);

    void evict(UUID id);

}
