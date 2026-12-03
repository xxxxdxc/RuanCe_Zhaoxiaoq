// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.owner;

import jakarta.annotation.Nullable;
import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.HasOwnerId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;

import java.util.List;
import java.util.Set;

public interface OwnerService {

    Set<EntityId> fetchOwnersHierarchy(TenantId tenantId, EntityId ownerId);

    @Nullable
    EntityId getOwner(TenantId tenantId, EntityId entityId);

    Set<EntityId> getOwners(TenantId tenantId, EntityId entityId);

    Set<EntityId> getOwners(TenantId tenantId, EntityId entityId, HasOwnerId hasOwnerId);

    Set<EntityId> getOwners(TenantId tenantId, EntityGroupId entityGroupId);

    void clearOwners(EntityId entityId);

    PageData<EntityInfo> findTenantOwnerByTenantId(TenantId tenantId, PageLink pageLink);

    PageData<EntityInfo> findCustomerOwnersByTenantIdIncludingTenant(TenantId tenantId, PageLink pageLink);

    PageData<EntityInfo> findCustomerOwnersByTenantId(TenantId tenantId, PageLink pageLink);

    PageData<EntityInfo> findCustomerOwnersByIdsAndTenantId(TenantId tenantId, List<CustomerId> ownerIds, PageLink pageLink);


}
