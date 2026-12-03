// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.fetch;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.ota.DeviceGroupOtaPackageService;

import java.util.ArrayList;
import java.util.List;

@AllArgsConstructor
@Slf4j
public class DeviceGroupOtaPackageEdgeEventFetcher implements EdgeEventFetcher {

    private final DeviceGroupOtaPackageService deviceGroupOtaPackageService;

    private final EntityGroupService entityGroupService;

    @Override
    public PageLink getPageLink(int pageSize) {
        return new PageLink(pageSize);
    }

    @Override
    public PageData<EdgeEvent> fetchEdgeEvents(TenantId tenantId, Edge edge, PageLink pageLink) throws Exception {
        PageData<EntityGroup> pageData = entityGroupService.findEdgeEntityGroupsByType(tenantId, edge.getId(), EntityType.DEVICE, pageLink);
        List<EdgeEvent> result = new ArrayList<>();
        if (!pageData.getData().isEmpty()) {
            for (EntityGroup entityGroup : pageData.getData()) {
                deviceGroupOtaPackageService.findDeviceGroupOtaPackageByGroupId(entityGroup.getId())
                        .forEach(otaPackage -> {
                            result.add(EdgeUtils.constructEdgeEvent(tenantId, edge.getId(), EdgeEventType.DEVICE_GROUP_OTA,
                                    EdgeEventActionType.UPDATED, otaPackage.getGroupId(), JacksonUtil.valueToTree(otaPackage)));
                        });
            }
        }
        return new PageData<>(result, 1, result.size(), false);
    }

}
