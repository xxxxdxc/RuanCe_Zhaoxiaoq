// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync.ie.importing.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.dao.resource.ImageService;
import com.sconnect.server.dao.resource.ResourceService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesImportCtx;

@Service
@ScCoreComponent
@RequiredArgsConstructor
public class ResourceImportService extends BaseEntityImportService<ScResourceId, ScResource, EntityExportData<ScResource>> {

    private final ResourceService resourceService;
    private final ImageService imageService;

    @Override
    protected void setOwner(TenantId tenantId, ScResource resource, IdProvider idProvider) {
        resource.setTenantId(tenantId);
    }

    @Override
    protected ScResource prepare(EntitiesImportCtx ctx, ScResource resource, ScResource oldResource, EntityExportData<ScResource> exportData, IdProvider idProvider) {
        return resource;
    }

    @Override
    protected ScResource findExistingEntity(EntitiesImportCtx ctx, ScResource resource, IdProvider idProvider) {
        ScResource existingResource = super.findExistingEntity(ctx, resource, idProvider);
        if (existingResource == null && ctx.isFindExistingByName()) {
            existingResource = resourceService.findResourceByTenantIdAndKey(ctx.getTenantId(), resource.getResourceType(), resource.getResourceKey());
        }
        return existingResource;
    }

    @Override
    protected ScResource deepCopy(ScResource resource) {
        return new ScResource(resource);
    }

    @Override
    protected void cleanupForComparison(ScResource resource) {
        super.cleanupForComparison(resource);
        resource.setSearchText(null);
        if (resource.getDescriptor() != null && resource.getDescriptor().isNull()) {
            resource.setDescriptor(null);
        }
    }

    @Override
    protected ScResource saveOrUpdate(EntitiesImportCtx ctx, ScResource resource, EntityExportData<ScResource> exportData, IdProvider idProvider, CompareResult compareResult) {
        if (resource.getResourceType() == ResourceType.IMAGE) {
            return new ScResource(imageService.saveImage(resource));
        } else {
            if (compareResult.isExternalIdChangedOnly()) {
                resource = resourceService.saveResource(resource, false);
            } else {
                resource = resourceService.saveResource(resource);
            }
            resource.setData(null);
            resource.setPreview(null);
            return resource;
        }
    }

    @Override
    protected void onEntitySaved(User user, ScResource savedResource, ScResource oldResource) throws SconnectException {
        super.onEntitySaved(user, savedResource, oldResource);
        clusterService.onResourceChange(savedResource, null);
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.SC_RESOURCE;
    }

}
