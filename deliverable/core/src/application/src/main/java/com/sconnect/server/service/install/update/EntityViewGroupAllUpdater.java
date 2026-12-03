// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.install.update;

import com.sconnect.server.common.data.EntityView;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityViewId;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.dao.entityview.EntityViewService;
import com.sconnect.server.dao.group.EntityGroupService;

class EntityViewGroupAllUpdater extends EntityGroupAllPaginatedUpdater<EntityViewId, EntityView> {

    private final EntityViewService entityViewService;

    public EntityViewGroupAllUpdater(EntityViewService entityViewService, CustomerService customerService,
                                     EntityGroupService entityGroupService, EntityGroup groupAll, boolean fetchAllTenantEntities) {
        super(customerService,
                entityGroupService,
                groupAll,
                fetchAllTenantEntities,
                (tenantId, pageLink) -> entityViewService.findEntityViewByTenantId(tenantId, pageLink),
                (tenantId, entityViewIds) -> entityViewService.findEntityViewsByTenantIdAndIdsAsync(tenantId, entityViewIds),
                entityId -> new EntityViewId(entityId.getId()),
                entityView -> entityView.getId());
        this.entityViewService = entityViewService;
    }


    @Override
    protected void unassignFromCustomer(EntityView entity) {
        entity.setCustomerId(new CustomerId(CustomerId.NULL_UUID));
        entityViewService.saveEntityView(entity);
    }

    @Override
    protected String getName() {
        return "Entity views group all updater";
    }

}
