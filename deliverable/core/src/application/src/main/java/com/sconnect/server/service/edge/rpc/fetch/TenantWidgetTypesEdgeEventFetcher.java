// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.fetch;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.widget.DeprecatedFilter;
import com.sconnect.server.common.data.widget.WidgetTypeFilter;
import com.sconnect.server.common.data.widget.WidgetTypeInfo;
import com.sconnect.server.dao.widget.WidgetTypeService;

@Slf4j
public class TenantWidgetTypesEdgeEventFetcher extends BaseWidgetTypesEdgeEventFetcher {

    public TenantWidgetTypesEdgeEventFetcher(WidgetTypeService widgetTypeService) {
        super(widgetTypeService);
    }
    @Override
    protected PageData<WidgetTypeInfo> findWidgetTypes(TenantId tenantId, PageLink pageLink) {
        return widgetTypeService.findTenantWidgetTypesByTenantIdAndPageLink(
                WidgetTypeFilter.builder()
                        .tenantId(tenantId)
                        .fullSearch(false)
                        .deprecatedFilter(DeprecatedFilter.ALL)
                        .widgetTypes(null).build(),
                pageLink);
    }
}
