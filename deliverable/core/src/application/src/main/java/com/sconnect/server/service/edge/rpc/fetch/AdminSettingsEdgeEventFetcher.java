// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.fetch;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.AdminSettings;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.settings.AdminSettingsService;

@AllArgsConstructor
@Slf4j
public class AdminSettingsEdgeEventFetcher extends BasePageableEdgeEventFetcher<AdminSettings> {

    private final AdminSettingsService adminSettingsService;
    private final TenantId fetcherTenantId;

    @Override
    PageData<AdminSettings> fetchEntities(TenantId tenantId, Edge edge, PageLink pageLink) {
        return adminSettingsService.findAllByTenantId(fetcherTenantId, pageLink);
    }

    @Override
    EdgeEvent constructEdgeEvent(TenantId tenantId, Edge edge, AdminSettings adminSettings) {
        return EdgeUtils.constructEdgeEvent(tenantId, edge.getId(), EdgeEventType.ADMIN_SETTINGS,
                EdgeEventActionType.UPDATED, adminSettings.getId(), null);
    }
}
