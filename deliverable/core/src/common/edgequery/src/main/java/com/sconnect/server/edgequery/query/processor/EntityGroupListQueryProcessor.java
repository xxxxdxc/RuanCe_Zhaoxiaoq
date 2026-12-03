// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EntityGroupListFilter;
import com.sconnect.server.edgequery.data.EntityData;
import com.sconnect.server.edgequery.data.EntityGroupData;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class EntityGroupListQueryProcessor extends AbstractEntityGroupQueryProcessor<EntityGroupListFilter> {

    private final String groupType;
    private final Set<UUID> groupIds;

    public EntityGroupListQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query) {
        super(repo, ctx, query, (EntityGroupListFilter) query.getEntityFilter());
        this.groupType = filter.getGroupType().name();
        this.groupIds = filter.getEntityGroupList().stream().map(UUID::fromString).collect(Collectors.toSet());
    }

    @Override
    protected void processCustomerGenericRead(UUID customerId, Consumer<EntityData<?>> processor) {
        var customers = repository.getAllCustomers(customerId);
        processAll(ed -> {
            if (checkCustomerHierarchy(customers, ed)) {
                processor.accept(ed);
            }
        });
    }

    @Override
    protected void processGroupsOnly(List<GroupPermissions> groupPermissions, Consumer<EntityData<?>> processor) {
        Set<UUID> allowedGroupIds = groupPermissions.stream().map(GroupPermissions::getGroupId)
                .filter(this.groupIds::contains).collect(Collectors.toSet());

        checkGroupIds(allowedGroupIds, processor);
    }

    @Override
    protected void processAll(Consumer<EntityData<?>> processor) {
        checkGroupIds(groupIds, processor);
    }

    @Override
    protected int getProbableResultSize() {
        return groupIds.size();
    }

    @Override
    protected boolean matches(EntityData ed) {
        return super.matches(ed) && groupType.equals(ed.getFields().getType());
    }

    private void checkGroupIds(Set<UUID> allowedGroupIds, Consumer<EntityData<?>> processor) {
        for (UUID groupId : allowedGroupIds) {
            EntityGroupData entityGroup = repository.getEntityGroup(groupId);
            if (matches(entityGroup)) {
                processor.accept(entityGroup);
            }
        }
    }

}
