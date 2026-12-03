// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.security.permission;

import jakarta.annotation.Nullable;
import com.sconnect.server.common.data.BaseData;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.EntityView;
import com.sconnect.server.common.data.HasOwnerId;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.agent.Agent;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UUIDBased;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.List;
import java.util.Set;
import java.util.function.Function;


public interface OwnersCacheService {

    Set<EntityId> fetchOwnersHierarchy(TenantId tenantId, EntityId entityId);

    Set<EntityId> getOwners(TenantId tenantId, EntityId entityId, HasOwnerId hasOwnerId);

    Set<EntityId> getOwners(TenantId tenantId, EntityGroupId entityGroupId);

    @Nullable
    EntityId getOwner(TenantId tenantId, EntityId entityId);

    void clearOwners(EntityId entityId);

    Set<EntityId> getChildOwners(TenantId tenantId, EntityId parentOwnerId);

    void changeDashboardOwner(TenantId tenantId, EntityId targetOwnerId, Dashboard dashboard) throws SconnectException;

    void changeUserOwner(TenantId tenantId, EntityId targetOwnerId, User user) throws SconnectException;

    void changeCustomerOwner(TenantId tenantId, EntityId targetOwnerId, Customer customer) throws SconnectException;

    void changeEntityViewOwner(TenantId tenantId, EntityId targetOwnerId, EntityView entityView) throws SconnectException;

    void changeEdgeOwner(TenantId tenantId, EntityId targetOwnerId, Edge edge) throws SconnectException;

    void changeAssetOwner(TenantId tenantId, EntityId targetOwnerId, Asset asset) throws SconnectException;

    void changeDeviceOwner(TenantId tenantId, EntityId targetOwnerId, Device device) throws SconnectException;

    void changeAgentOwner(TenantId tenantId, EntityId targetOwnerId, Agent agent) throws SconnectException;

    void changeEntityOwner(TenantId tenantId, EntityId targetOwnerId, EntityId entityId) throws SconnectException;

    boolean isChildOwner(TenantId tenantId, CustomerId parentOwnerId, CustomerId childOwnerId);

    <E extends BaseData<? extends UUIDBased>> PageData<E>
    getGroupEntities(TenantId tenantId, SecurityUser securityUser, EntityType entityType, Operation operation, PageLink pageLink,
                     Function<List<EntityGroupId>, PageData<E>> getEntitiesFunction) throws Exception;

    void changeEntityOwner(TenantId tenantId, EntityId entityId, EntityId targetOwnerId, EntityId currentOwnerId) throws SconnectException;

    Set<EntityId> getOwnedEntities(TenantId tenantId, EntityId ownerId, int fetchPackSize);

}
