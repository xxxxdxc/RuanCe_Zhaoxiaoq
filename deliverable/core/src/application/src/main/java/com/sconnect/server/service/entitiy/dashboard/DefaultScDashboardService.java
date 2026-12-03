// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.dashboard;

import lombok.AllArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.DashboardId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.dashboard.DashboardService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;
import com.sconnect.server.service.resource.ScResourceService;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.List;

@Service
@ScCoreComponent
@AllArgsConstructor
public class DefaultScDashboardService extends AbstractScEntityService implements ScDashboardService {

    private final DashboardService dashboardService;
    private final ScResourceService scResourceService;

    @Override
    public Dashboard save(Dashboard dashboard, List<EntityGroup> entityGroups, SecurityUser user) throws Exception {
        ActionType actionType = dashboard.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        TenantId tenantId = dashboard.getTenantId();

        if (CollectionUtils.isNotEmpty(dashboard.getResources())) {
            scResourceService.importResources(dashboard.getResources(), user);
        }

        try {
            Dashboard savedDashboard = checkNotNull(dashboardService.saveDashboard(dashboard));
            autoCommit(user, savedDashboard.getId());
            createOrUpdateGroupEntity(tenantId, savedDashboard, entityGroups, actionType, user);
            return savedDashboard;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.DASHBOARD), dashboard, actionType, user, e);
            throw e;
        }
    }

    @Override
    public void delete(Dashboard dashboard, User user) {
        ActionType actionType = ActionType.DELETED;
        DashboardId dashboardId = dashboard.getId();
        TenantId tenantId = dashboard.getTenantId();
        try {
            dashboardService.deleteDashboard(tenantId, dashboardId);
            logEntityActionService.logEntityAction(tenantId, dashboardId, dashboard, null, actionType, user, dashboardId.toString());
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.DASHBOARD), actionType, user, e, dashboardId.toString());
            throw e;
        }
    }

}
