// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync.ie.exporting.impl;

import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesExportCtx;

import java.util.Set;

@Service
@ScCoreComponent
public class ResourceExportService extends BaseEntityExportService<ScResourceId, ScResource, EntityExportData<ScResource>> {

    @Override
    protected void setAdditionalExportData(EntitiesExportCtx<?> ctx, ScResource resource, EntityExportData<ScResource> exportData) throws SconnectException {
        super.setAdditionalExportData(ctx, resource, exportData);
        resource.setPreview(null); // will be generated on import
    }

    @Override
    public Set<EntityType> getSupportedEntityTypes() {
        return Set.of(EntityType.SC_RESOURCE);
    }

}
