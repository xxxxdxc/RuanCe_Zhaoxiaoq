// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.fetch;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.resource.ResourceService;

@AllArgsConstructor
@Slf4j
public class TenantResourcesEdgeEventFetcher extends BasePageableEdgeEventFetcher<ScResource> {

    private final ResourceService resourceService;

    @Override
    PageData<ScResource> fetchEntities(TenantId tenantId, Edge edge, PageLink pageLink) {
        return resourceService.findAllTenantResources(tenantId, pageLink);
    }

    @Override
    EdgeEvent constructEdgeEvent(TenantId tenantId, Edge edge, ScResource scResource) {
        return EdgeUtils.constructEdgeEvent(tenantId, edge.getId(), EdgeEventType.SC_RESOURCE,
                EdgeEventActionType.ADDED, scResource.getId(), null);
    }

}
