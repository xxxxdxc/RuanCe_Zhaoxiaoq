// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.permission.MergedGroupTypePermissionInfo;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edgequery.DataPoint;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EntityFilter;
import com.sconnect.server.edgequery.data.EntityData;
import com.sconnect.server.edgequery.query.DataKey;
import com.sconnect.server.edgequery.query.EdgeQueryDataQuery;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.query.SortableEntityData;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static com.sconnect.server.edgequery.util.RepositoryUtils.checkFilters;
import static com.sconnect.server.edgequery.util.RepositoryUtils.getSortValue;

public abstract class AbstractQueryProcessor<T extends EntityFilter> implements EntityQueryProcessor {

    protected final TenantRepo repository;
    protected final QueryContext ctx;
    protected final EdgeQueryQuery query;
    protected final DataKey sortKey;
    protected final T filter;

    public AbstractQueryProcessor(TenantRepo repository, QueryContext ctx, EdgeQueryQuery query, T filter) {
        this.repository = repository;
        this.ctx = ctx;
        this.query = query;
        this.sortKey = query instanceof EdgeQueryDataQuery dataQuery ? dataQuery.getSortKey() : null;
        this.filter = filter;
    }

    protected CombinedPermissions getCombinedPermissions(UUID id, boolean genericRead, boolean genericAttrs, boolean genericTs, List<GroupPermissions> groupPermissions) {
        return getCombinedPermissionsInternal(id, genericRead, genericRead && genericAttrs, genericRead && genericTs, groupPermissions);
    }

    protected CombinedPermissions getCombinedPermissions(UUID id, List<GroupPermissions> groupPermissions) {
        return getCombinedPermissionsInternal(id, false, false, false, groupPermissions);
    }

    protected CombinedPermissions getCombinedPermissionsInternal(UUID id, boolean read, boolean readAttrs, boolean readTs, List<GroupPermissions> groupPermissions) {
        for (GroupPermissions eg : groupPermissions) {
            if (read && readAttrs && readTs) {
                break;
            }
            boolean hasMorePermissions = !read || (!readAttrs && eg.readAttrs) || (!readTs && eg.readTs);
            if (hasMorePermissions && repository.contains(eg.groupId, id)) {
                read = true;
                readAttrs = readAttrs || eg.readAttrs;
                readTs = readTs || eg.readTs;
            }
        }
        return new CombinedPermissions(read, readAttrs, readTs);
    }

    protected SortableEntityData toSortDataGroupsOnly(EntityData<?> ed, List<GroupPermissions> groupPermissions) {
        SortableEntityData sortData;
        CombinedPermissions permissions = getCombinedPermissions(ed.getId(), groupPermissions);
        if (permissions.isRead()) {
            sortData = toSortData(ed, permissions);
        } else {
            sortData = null;
        }
        return sortData;
    }

    protected SortableEntityData toSortData(EntityData<?> ed, boolean readAttrs, boolean readTs) {
        SortableEntityData sortData = new SortableEntityData(ed);
        sortData.setSortValue(getSortValue(ed, sortKey, ctx));
        sortData.setReadAttrs(readAttrs);
        sortData.setReadTs(readTs);
        return sortData;
    }

    protected SortableEntityData toSortData(EntityData<?> ed, Permissions permissions) {
        return toSortData(ed, permissions.isReadAttrs(), permissions.isReadTs());
    }

    protected static List<GroupPermissions> toGroupPermissions(MergedGroupTypePermissionInfo readPermissions,
                                                               MergedGroupTypePermissionInfo readAttrPermissions,
                                                               MergedGroupTypePermissionInfo readTsPermissions) {
        List<GroupPermissions> permissions = new ArrayList<>();
        for (EntityGroupId egId : readPermissions.getEntityGroupIds()) {
            permissions.add(new GroupPermissions(egId.getId(),
                    readAttrPermissions.getEntityGroupIds() != null && readAttrPermissions.getEntityGroupIds().contains(egId),
                    readTsPermissions.getEntityGroupIds() != null && readTsPermissions.getEntityGroupIds().contains(egId)));
        }
        return permissions;
    }

    protected static boolean checkCustomerHierarchy(Set<UUID> customers, EntityData<?> ed) {
        return ed.getPermissionCustomerId() != null && customers.contains(ed.getPermissionCustomerId());
    }

    protected void process(Collection<EntityData<?>> entities, Consumer<EntityData<?>> processor) {
        for (EntityData<?> ed : entities) {
            if (matches(ed)) {
                processor.accept(ed);
            }
        }
    }

    protected boolean matches(EntityData<?> ed) {
        return checkFilters(query, ed);
    }

}
