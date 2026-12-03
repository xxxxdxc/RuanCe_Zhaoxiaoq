// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.fetch;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.menu.CustomMenu;
import com.sconnect.server.common.data.menu.CustomMenuFilter;
import com.sconnect.server.common.data.menu.CustomMenuInfo;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.menu.CustomMenuService;

import java.util.ArrayList;
import java.util.List;

@AllArgsConstructor
@Slf4j
public class SystemCustomMenuEdgeEventFetcher implements EdgeEventFetcher {

    private final CustomMenuService customMenuService;

    @Override
    public PageLink getPageLink(int pageSize) {
        return new PageLink(pageSize);
    }

    @Override
    public PageData<EdgeEvent> fetchEdgeEvents(TenantId tenantId, Edge edge, PageLink pageLink) throws Exception {
        CustomMenuFilter customMenuFilter = CustomMenuFilter.builder()
                .tenantId(TenantId.SYS_TENANT_ID)
                .customerId(edge.getCustomerId())
                .scope(null)
                .assigneeType(null)
                .build();
        PageData<CustomMenuInfo> customMenuInfos = customMenuService.findCustomMenuInfos(tenantId, customMenuFilter, pageLink);
        List<EdgeEvent> events = new ArrayList<>();
        for (var cm : customMenuInfos.getData()) {
            CustomMenu customMenu = customMenuService.findCustomMenuById(cm.getTenantId(), cm.getId());
            events.add(EdgeUtils.constructEdgeEvent(tenantId, edge.getId(), EdgeEventType.CUSTOM_MENU, EdgeEventActionType.UPDATED, null, JacksonUtil.valueToTree(customMenu)));
        }
        return new PageData<>(events, customMenuInfos.getTotalPages(), customMenuInfos.getTotalElements(), customMenuInfos.hasNext());
    }

}
