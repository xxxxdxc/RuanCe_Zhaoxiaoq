// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.sync.ie.exporting.impl;

import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesExportCtx;

import java.util.Set;

@Service
@ScCoreComponent
public class CustomerExportService extends BaseEntityExportService<CustomerId, Customer, EntityExportData<Customer>> {

    @Override
    protected void setRelatedEntities(EntitiesExportCtx<?> ctx, Customer customer, EntityExportData<Customer> exportData) {
        customer.setParentCustomerId(getExternalIdOrElseInternal(ctx, customer.getParentCustomerId()));
    }

    @Override
    public Set<EntityType> getSupportedEntityTypes() {
        return Set.of(EntityType.CUSTOMER);
    }

}
