// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.DeviceSearchQueryFilter;
import com.sconnect.server.common.data.util.CollectionsUtil;
import com.sconnect.server.edgequery.data.EntityData;
import com.sconnect.server.edgequery.data.ProfileAwareData;
import com.sconnect.server.edgequery.data.RelationInfo;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class DeviceSearchQueryProcessor extends AbstractEntitySearchQueryProcessor<DeviceSearchQueryFilter> {

    private final Set<UUID> entityProfileIds = new HashSet<>();

    public DeviceSearchQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query) {
        super(repo, ctx, query, (DeviceSearchQueryFilter) query.getEntityFilter());
        if (CollectionsUtil.isNotEmpty(filter.getDeviceTypes())) {
            var profileNamesSet = new HashSet<>(this.filter.getDeviceTypes());
            for (EntityData<?> dp : repo.getEntitySet(EntityType.DEVICE_PROFILE)) {
                if (profileNamesSet.contains(dp.getFields().getName())) {
                    entityProfileIds.add(dp.getId());
                }
            }
        }
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.DEVICE;
    }

    @Override
    protected boolean check(RelationInfo relationInfo) {
        return super.check(relationInfo) &&
                (entityProfileIds.isEmpty() || entityProfileIds.contains(((ProfileAwareData<?>) relationInfo.getTarget()).getFields().getProfileId()));
    }

}
