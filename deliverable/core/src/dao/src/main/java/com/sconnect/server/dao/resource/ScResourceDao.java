// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.resource;

import com.sconnect.server.common.data.ResourceSubType;
import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.ScResourceDataInfo;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.ExportableEntityDao;
import com.sconnect.server.dao.TenantEntityWithDataDao;

import java.util.List;

public interface ScResourceDao extends Dao<ScResource>, TenantEntityWithDataDao, ExportableEntityDao<ScResourceId, ScResource> {

    ScResource findResourceByTenantIdAndKey(TenantId tenantId, ResourceType resourceType, String resourceId);

    PageData<ScResource> findAllByTenantId(TenantId tenantId, PageLink pageLink);

    PageData<ScResource> findResourcesByTenantIdAndResourceType(TenantId tenantId,
                                                                ResourceType resourceType,
                                                                ResourceSubType resourceSubType,
                                                                PageLink pageLink);

    List<ScResource> findResourcesByTenantIdAndResourceType(TenantId tenantId,
                                                            ResourceType resourceType,
                                                            ResourceSubType resourceSubType,
                                                            String[] objectIds,
                                                            String searchText);

    byte[] getResourceData(TenantId tenantId, ScResourceId resourceId);

    byte[] getResourcePreview(TenantId tenantId, ScResourceId resourceId);

    long getResourceSize(TenantId tenantId, ScResourceId resourceId);

    ScResourceDataInfo getResourceDataInfo(TenantId tenantId, ScResourceId resourceId);

    void deleteAllTenantResourcesByResourceKey(String resourceKey);
}
