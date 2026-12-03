// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.sync.ie.exporting.impl;

import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ExportableEntity;
import com.sconnect.server.common.data.GroupEntity;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesExportCtx;

import java.util.Set;

@Service
@ScCoreComponent
public class DefaultGroupEntityExportService<I extends EntityId, E extends ExportableEntity<I> & GroupEntity<I>, D extends EntityExportData<E>> extends BaseEntityExportService<I, E, D> {

    @Override
    protected final void setAdditionalExportData(EntitiesExportCtx<?> ctx, E entity, D exportData) throws SconnectException {
        super.setAdditionalExportData(ctx, entity, exportData);
    }


    @Override
    public Set<EntityType> getSupportedEntityTypes() {
        return Set.of(EntityType.DEVICE, EntityType.CUSTOMER, EntityType.ASSET, EntityType.DASHBOARD, EntityType.ENTITY_VIEW);
    }

}
