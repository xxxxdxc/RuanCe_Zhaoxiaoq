// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.resource;

import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.ScResourceInfoFilter;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;

import java.util.List;
import java.util.Set;

public interface ScResourceInfoDao extends Dao<ScResourceInfo> {

    PageData<ScResourceInfo> findAllTenantResourcesByTenantId(ScResourceInfoFilter filter, PageLink pageLink);

    PageData<ScResourceInfo> findTenantResourcesByTenantId(ScResourceInfoFilter filter, PageLink pageLink);

    ScResourceInfo findByTenantIdAndKey(TenantId tenantId, ResourceType resourceType, String resourceKey);

    ScResourceInfo findByTenantIdAndCustomerIdAndKey(TenantId tenantId, CustomerId customerId, ResourceType resourceType, String resourceKey);

    boolean existsByTenantIdAndResourceTypeAndResourceKey(TenantId tenantId, ResourceType resourceType, String resourceKey);

    Set<String> findKeysByTenantIdAndResourceTypeAndResourceKeyPrefix(TenantId tenantId, ResourceType resourceType, String prefix);

    List<ScResourceInfo> findByTenantIdAndEtagAndKeyStartingWith(TenantId tenantId, String etag, String query);

    ScResourceInfo findSystemOrTenantResourceByEtag(TenantId tenantId, ResourceType resourceType, String etag);

    ScResourceInfo findSystemOrCustomerImageByEtag(TenantId tenantId, CustomerId customerId, ResourceType resourceType, String etag);

    boolean existsByPublicResourceKey(ResourceType resourceType, String publicResourceKey);

    ScResourceInfo findPublicResourceByKey(ResourceType resourceType, String publicResourceKey);

    List<ScResourceInfo> findSystemOrTenantResourcesByIds(TenantId tenantId, List<ScResourceId> resourceIds);
}
