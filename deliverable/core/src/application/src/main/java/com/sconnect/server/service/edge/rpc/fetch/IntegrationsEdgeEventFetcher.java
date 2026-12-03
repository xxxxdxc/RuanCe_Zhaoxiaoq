// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.fetch;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.integration.IntegrationService;

@AllArgsConstructor
@Slf4j
public class IntegrationsEdgeEventFetcher extends BasePageableEdgeEventFetcher<Integration> {

    private final IntegrationService integrationService;

    @Override
    PageData<Integration> fetchEntities(TenantId tenantId, Edge edge, PageLink pageLink) {
        return integrationService.findIntegrationsByTenantIdAndEdgeId(tenantId, edge.getId(), pageLink);
    }

    @Override
    EdgeEvent constructEdgeEvent(TenantId tenantId, Edge edge, Integration integration) {
        return EdgeUtils.constructEdgeEvent(tenantId, edge.getId(), EdgeEventType.INTEGRATION,
                EdgeEventActionType.ADDED, integration.getId(), null);
    }

}
