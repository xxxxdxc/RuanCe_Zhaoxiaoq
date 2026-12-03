// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.sync.ie.exporting.impl;

import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesExportCtx;

import java.util.Set;

@Service
@ScCoreComponent
public class IntegrationExportService extends BaseEntityExportService<IntegrationId, Integration, EntityExportData<Integration>> {

    @Override
    protected void setRelatedEntities(EntitiesExportCtx<?> ctx, Integration integration, EntityExportData<Integration> exportData) {
        integration.setDefaultConverterId(getExternalIdOrElseInternal(ctx, integration.getDefaultConverterId()));
        integration.setDownlinkConverterId(getExternalIdOrElseInternal(ctx, integration.getDownlinkConverterId()));
    }

    @Override
    public Set<EntityType> getSupportedEntityTypes() {
        return Set.of(EntityType.INTEGRATION);
    }

}
