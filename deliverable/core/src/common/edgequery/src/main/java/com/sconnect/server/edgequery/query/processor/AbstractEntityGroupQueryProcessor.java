// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EntityFilter;
import com.sconnect.server.edgequery.data.EntityGroupData;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.query.SortableEntityData;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public abstract class AbstractEntityGroupQueryProcessor<T extends EntityFilter> extends AbstractSingleEntityTypeQueryProcessor<T> {

    public AbstractEntityGroupQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query, T filter) {
        super(repo, ctx, query, filter);
    }

    @Override
    protected List<SortableEntityData> processCustomerGenericReadWithGroups(UUID customerId, boolean readAttrPermissions, boolean readTsPermissions, List<GroupPermissions> groupPermissions) {
        var genericReadResults = processCustomerGenericRead(customerId, readAttrPermissions, readTsPermissions);
        Map<UUID, SortableEntityData> mergedResult = new HashMap<>(genericReadResults.size());
        for (SortableEntityData sd : genericReadResults) {
            mergedResult.put(sd.getId(), sd);
        }
        for (GroupPermissions permissions : groupPermissions) {
            SortableEntityData alreadyAdded = mergedResult.get(permissions.groupId);
            if (alreadyAdded != null) {
                alreadyAdded.setReadAttrs(alreadyAdded.isReadAttrs() || permissions.readAttrs);
                alreadyAdded.setReadTs(alreadyAdded.isReadTs() || permissions.readTs);
            } else {
                EntityGroupData egData = repository.getEntityGroup(permissions.groupId);
                if (matches(egData)) {
                    SortableEntityData sortData = toSortData(egData, permissions);
                    mergedResult.put(egData.getId(), sortData);
                }
            }
        }
        return new ArrayList<>(mergedResult.values());
    }

    @Override
    protected CombinedPermissions getCombinedPermissionsInternal(UUID id, boolean read, boolean readAttrs, boolean readTs, List<GroupPermissions> groupPermissions) {
        for (GroupPermissions eg : groupPermissions) {
            if (read && readAttrs && readTs) {
                break;
            }
            if (eg.groupId.equals(id)) {
                read = true;
                readAttrs = readAttrs || eg.readAttrs;
                readTs = readTs || eg.readTs;
            }
        }
        return new CombinedPermissions(read, readAttrs, readTs);
    }

}
