// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.fetch;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.tenant.TenantService;

import java.util.List;

@AllArgsConstructor
@Slf4j
public class TenantEdgeEventFetcher extends BasePageableEdgeEventFetcher<Tenant> {

    private final TenantService tenantService;

    @Override
    PageData<Tenant> fetchEntities(TenantId tenantId, Edge edge, PageLink pageLink) {
        Tenant tenant = tenantService.findTenantById(tenantId);
        // returns PageData object to be in sync with other fetchers
        return new PageData<>(List.of(tenant), 1, 1, false);
    }

    @Override
    EdgeEvent constructEdgeEvent(TenantId tenantId, Edge edge, Tenant entity) {
        return EdgeUtils.constructEdgeEvent(tenantId, edge.getId(), EdgeEventType.TENANT,
                EdgeEventActionType.UPDATED, entity.getId(), null);
    }

}
