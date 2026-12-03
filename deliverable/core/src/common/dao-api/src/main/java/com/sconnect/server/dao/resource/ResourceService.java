// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.resource;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.ResourceExportData;
import com.sconnect.server.common.data.ResourceSubType;
import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.ScResourceDataInfo;
import com.sconnect.server.common.data.ScResourceDeleteResult;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.ScResourceInfoFilter;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.widget.WidgetTypeDetails;
import com.sconnect.server.dao.entity.EntityDaoService;

import java.util.Collection;
import java.util.List;

public interface ResourceService extends EntityDaoService {

    ScResource saveResource(ScResource resource);

    ScResource saveResource(ScResource resource, boolean doValidate);

    ScResource findResourceByTenantIdAndKey(TenantId tenantId, ResourceType resourceType, String resourceKey);

    ScResource findResourceById(TenantId tenantId, ScResourceId resourceId);

    byte[] getResourceData(TenantId tenantId, ScResourceId resourceId);

    ScResourceDataInfo getResourceDataInfo(TenantId tenantId, ScResourceId resourceId);

    ResourceExportData exportResource(ScResourceInfo resourceInfo);

    List<ResourceExportData> exportResources(TenantId tenantId, Collection<ScResourceInfo> resources);

    ScResource toResource(TenantId tenantId, ResourceExportData exportData);

    void importResources(TenantId tenantId, CustomerId customerId, List<ResourceExportData> resources);

    ScResourceInfo findResourceInfoById(TenantId tenantId, ScResourceId resourceId);

    ScResourceInfo findResourceInfoByTenantIdAndKey(TenantId tenantId, ResourceType resourceType, String resourceKey);

    PageData<ScResource> findAllTenantResources(TenantId tenantId, PageLink pageLink);

    ListenableFuture<ScResourceInfo> findResourceInfoByIdAsync(TenantId tenantId, ScResourceId resourceId);

    PageData<ScResourceInfo> findAllTenantResourcesByTenantId(ScResourceInfoFilter filter, PageLink pageLink);

    PageData<ScResourceInfo> findTenantResourcesByTenantId(ScResourceInfoFilter filter, PageLink pageLink);

    List<ScResource> findTenantResourcesByResourceTypeAndObjectIds(TenantId tenantId, ResourceType lwm2mModel, String[] objectIds);

    PageData<ScResource> findTenantResourcesByResourceTypeAndPageLink(TenantId tenantId, ResourceType lwm2mModel, PageLink pageLink);

    ScResourceDeleteResult deleteResource(TenantId tenantId, ScResourceId resourceId, boolean force);

    void deleteResourcesByTenantId(TenantId tenantId);

    long sumDataSizeByTenantId(TenantId tenantId);

    String calculateEtag(byte[] data);

    ScResourceInfo findSystemOrTenantResourceByEtag(TenantId tenantId, ResourceType resourceType, String etag);

    boolean updateResourcesUsage(TenantId tenantId, Dashboard dashboard);

    boolean updateResourcesUsage(TenantId tenantId, WidgetTypeDetails widgetTypeDetails);

    Collection<ScResourceInfo> getUsedResources(TenantId tenantId, Dashboard dashboard);

    Collection<ScResourceInfo> getUsedResources(TenantId tenantId, WidgetTypeDetails widgetTypeDetails);

    ScResource createOrUpdateSystemResource(ResourceType resourceType, ResourceSubType resourceSubType, String resourceKey, byte[] data);

    List<ScResourceInfo> findSystemOrTenantResourcesByIds(TenantId tenantId, List<ScResourceId> resourceIds);

}
