// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edge.rpc.fetch;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.domain.DomainInfo;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.domain.DomainService;

@AllArgsConstructor
@Slf4j
public class OAuth2EdgeEventFetcher extends BasePageableEdgeEventFetcher<DomainInfo> {

    private final DomainService domainService;
    private final TenantId tenantId;
    private final CustomerId customerId;

    @Override
    PageData<DomainInfo> fetchEntities(TenantId tenantId, Edge edge, PageLink pageLink) {
        return domainService.findDomainInfosByTenantIdAndCustomerId(this.tenantId, customerId, pageLink);
    }

    @Override
    EdgeEvent constructEdgeEvent(TenantId tenantId, Edge edge, DomainInfo domainInfo) {
        return EdgeUtils.constructEdgeEvent(tenantId, edge.getId(), EdgeEventType.DOMAIN,
                EdgeEventActionType.ADDED, domainInfo.getId(), null);
    }

}
