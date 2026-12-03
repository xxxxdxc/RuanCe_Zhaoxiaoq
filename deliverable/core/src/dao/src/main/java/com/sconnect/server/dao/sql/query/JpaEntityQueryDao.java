// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.sql.query;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.permission.MergedUserPermissions;
import com.sconnect.server.common.data.query.EntityCountQuery;
import com.sconnect.server.common.data.query.EntityData;
import com.sconnect.server.common.data.query.EntityDataQuery;
import com.sconnect.server.dao.entity.EntityQueryDao;

import java.util.List;

@Component
public class JpaEntityQueryDao implements EntityQueryDao {

    @Autowired
    private EntityQueryRepository entityQueryRepository;

    @Override
    public long countEntitiesByQuery(TenantId tenantId, CustomerId customerId, MergedUserPermissions userPermissions, EntityCountQuery query) {
        return entityQueryRepository.countEntitiesByQuery(tenantId, customerId, userPermissions, query);
    }

    @Override
    public PageData<EntityData> findEntityDataByQuery(TenantId tenantId, CustomerId customerId, MergedUserPermissions userPermissions, EntityDataQuery query) {
        return entityQueryRepository.findEntityDataByQuery(tenantId, customerId, userPermissions, query);
    }

    @Override
    public <T> PageData<T> findInCustomerHierarchyByRootCustomerIdOrOtherGroupIdsAndType(TenantId tenantId, CustomerId customerId, EntityType entityType, String type, List<EntityGroupId> groupIds, PageLink pageLink, EntityMapping<?, T> mapping, boolean mobile) {
        return entityQueryRepository.findInCustomerHierarchyByRootCustomerIdOrOtherGroupIdsAndType(tenantId, customerId, entityType, type, groupIds, pageLink, mapping, mobile);
    }
}
