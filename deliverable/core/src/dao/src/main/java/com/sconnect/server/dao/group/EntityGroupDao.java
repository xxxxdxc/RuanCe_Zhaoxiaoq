// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.group;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.ExportableEntityDao;
import com.sconnect.server.dao.TenantEntityDao;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface EntityGroupDao extends Dao<EntityGroup>, TenantEntityDao<EntityGroup>, ExportableEntityDao<EntityGroupId, EntityGroup> {

    PageData<EntityGroup> findEntityGroupsByType
            (UUID tenantId, UUID parentEntityId, EntityType parentEntityType, EntityType groupType, PageLink pageLink);

    PageData<EntityGroup> findEntityGroupsByType(UUID tenantId, EntityType groupType, PageLink pageLink);

    PageData<EntityGroup> findAllEntityGroupsByParentRelation(UUID tenantId, UUID parentEntityId, EntityType parentEntityType, PageLink pageLink);

    PageData<EntityGroup> findAllEntityGroups(UUID tenantId, UUID parentEntityId, EntityType parentEntityType, PageLink pageLink);

    Optional<EntityGroup> findEntityGroupByTypeAndName(UUID tenantId, UUID parentEntityId,
                                                       EntityType parentEntityType, EntityType groupType, String name);

    @Deprecated(since = "3.7.1", forRemoval = true)
    ListenableFuture<Optional<EntityGroup>> findEntityGroupByTypeAndNameAsync(UUID tenantId, UUID parentEntityId,
                                                                              EntityType parentEntityType, EntityType groupType, String name);

    ListenableFuture<PageData<EntityId>> findGroupEntityIds(EntityType entityType, UUID groupId, PageLink pageLink);

    PageData<EntityId> findGroupEntityIdsSync(EntityType entityType, UUID groupId, PageLink pageLink);

    PageData<EntityGroup> findEdgeEntityGroupsByType(UUID tenantId, UUID edgeId, String relationType, PageLink pageLink);

    PageData<EntityGroup> findEdgeEntityGroupsByOwnerIdAndType(UUID tenantId, UUID edgeId, UUID ownerId, String relationType, PageLink pageLink);

    Set<String> findUserGroupNamesByUserId(TenantId tenantId, UserId userId);

}
