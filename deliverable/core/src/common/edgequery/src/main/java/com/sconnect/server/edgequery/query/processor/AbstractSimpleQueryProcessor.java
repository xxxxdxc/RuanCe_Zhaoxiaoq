// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EntityFilter;
import com.sconnect.server.edgequery.data.CustomerData;
import com.sconnect.server.edgequery.data.EntityData;
import com.sconnect.server.edgequery.data.EntityGroupData;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.query.SortableEntityData;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public abstract class AbstractSimpleQueryProcessor<T extends EntityFilter> extends AbstractSingleEntityTypeQueryProcessor<T> {

    private final EntityType entityType;

    public AbstractSimpleQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query, T filter, EntityType entityType) {
        super(repo, ctx, query, filter);
        this.entityType = entityType;
    }

    @Override
    protected void processCustomerGenericRead(UUID customerId, Consumer<EntityData<?>> processor) {
        var customers = repository.getEntityMap(EntityType.CUSTOMER);
        for (UUID cId : repository.getAllCustomers(customerId)) {
            var customerData = (CustomerData) customers.get(cId);
            if (customerData != null) {
                process(customerData.getEntities(entityType), processor);
            }
        }
    }

    @Override
    protected List<SortableEntityData> processCustomerGenericReadWithGroups(UUID customerId, boolean readAttrPermissions, boolean readTsPermissions, List<GroupPermissions> groupPermissions) {
        var genericReadResults = processCustomerGenericRead(customerId, readAttrPermissions, readTsPermissions);
        Map<UUID, SortableEntityData> mergedResult = new HashMap<>(genericReadResults.size());
        for (SortableEntityData sd : genericReadResults) {
            mergedResult.put(sd.getId(), sd);
        }

        for (GroupPermissions permissions : groupPermissions) {
            EntityGroupData egData = repository.getEntityGroup(permissions.groupId);
            for (EntityData<?> ed : egData.getEntities()) {
                SortableEntityData alreadyAdded = mergedResult.get(ed.getId());
                if (alreadyAdded != null) {
                    alreadyAdded.setReadAttrs(alreadyAdded.isReadAttrs() || permissions.readAttrs);
                    alreadyAdded.setReadTs(alreadyAdded.isReadTs() || permissions.readTs);
                } else {
                    if (matches(ed)) {
                        SortableEntityData sortData = toSortData(ed, permissions);
                        mergedResult.put(ed.getId(), sortData);
                    }
                }
            }
        }
        return new ArrayList<>(mergedResult.values());
    }

    @Override
    protected void processGroupsOnly(List<GroupPermissions> groupPermissions, Consumer<EntityData<?>> processor) {
        for (GroupPermissions groupPermission : groupPermissions) {
            EntityGroupData egData = repository.getEntityGroup(groupPermission.groupId);
            process(egData.getEntities(), processor);
        }
    }

    @Override
    protected void processAll(Consumer<EntityData<?>> processor) {
        process(repository.getEntitySet(entityType), processor);
    }

    @Override
    protected int getProbableResultSize() {
        return 1024;
    }

}
