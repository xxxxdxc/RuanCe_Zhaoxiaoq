// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.tenant;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.TenantInfo;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.TenantProfileId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.entity.EntityDaoService;

import java.util.List;
import java.util.function.Consumer;

public interface TenantService extends EntityDaoService {

    Tenant findTenantById(TenantId tenantId);

    TenantInfo findTenantInfoById(TenantId tenantId);

    ListenableFuture<Tenant> findTenantByIdAsync(TenantId callerId, TenantId tenantId);

    ListenableFuture<List<Tenant>> findTenantsByIdsAsync(TenantId callerId, List<TenantId> tenantIds);

    List<Tenant> findTenantsByIds(TenantId callerId, List<TenantId> tenantIds);

    Tenant saveTenant(Tenant tenant);

    /**
     * Creates the tenant with the id already carried by the payload, skipping the update
     * validation that {@link #saveTenant(Tenant)} applies to entities with an id. The edge
     * needs this on the first sync: the cloud sends the tenant as an update while the local
     * database is still empty.
     */
    Tenant createTenantWithId(Tenant tenant);

    Tenant saveTenant(Tenant tenant, Consumer<TenantId> defaultEntitiesCreator);

    boolean tenantExists(TenantId tenantId);

    void deleteTenant(TenantId tenantId);

    PageData<Tenant> findTenants(PageLink pageLink);

    PageData<TenantInfo> findTenantInfos(PageLink pageLink);

    List<TenantId> findTenantIdsByTenantProfileId(TenantProfileId tenantProfileId);

    Tenant findTenantByName(String name);

    void deleteTenants();

    PageData<TenantId> findTenantsIds(PageLink pageLink);

}
