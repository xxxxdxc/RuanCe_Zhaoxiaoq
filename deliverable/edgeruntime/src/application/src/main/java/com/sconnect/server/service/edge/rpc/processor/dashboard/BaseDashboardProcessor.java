// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor.dashboard;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.DashboardId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.gen.edge.v1.DashboardUpdateMsg;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

import java.util.UUID;

@Slf4j
public abstract class BaseDashboardProcessor extends BaseEdgeProcessor {

    @Autowired
    private DataValidator<Dashboard> dashboardValidator;

    protected boolean saveOrUpdateDashboard(TenantId tenantId, DashboardId dashboardId, DashboardUpdateMsg dashboardUpdateMsg) throws SconnectException {
        boolean created = false;
        Dashboard dashboard = JacksonUtil.fromString(dashboardUpdateMsg.getEntity(), Dashboard.class, true);
        if (dashboard == null) {
            throw new RuntimeException("[{" + tenantId + "}] dashboardUpdateMsg {" + dashboardUpdateMsg + "} cannot be converted to dashboard");
        }
        Dashboard dashboardById = edgeCtx.getDashboardService().findDashboardById(tenantId, dashboardId);
        if (dashboardById == null) {
            created = true;
            dashboard.setId(null);
        } else {
            dashboard.setId(dashboardId);
            changeOwnerIfRequired(tenantId, null, dashboardId);
        }
        if (isSaveRequired(dashboardById, dashboard)) {
            if (isCustomerNotExists(tenantId, dashboard.getCustomerId())) {
                dashboard.setCustomerId(null);
            }
            dashboardValidator.validate(dashboard, Dashboard::getTenantId);
            if (created) {
                dashboard.setId(dashboardId);
            }
            Dashboard savedDashboard = edgeCtx.getDashboardService().saveDashboard(dashboard, false);
            if (created) {
                edgeCtx.getEntityGroupService().addEntityToEntityGroupAll(savedDashboard.getTenantId(), savedDashboard.getOwnerId(), savedDashboard.getId());
            }
        }
        safeAddToEntityGroup(tenantId, dashboardUpdateMsg, dashboardId);
        return created;
    }

    private void safeAddToEntityGroup(TenantId tenantId, DashboardUpdateMsg dashboardUpdateMsg, DashboardId dashboardId) {
        if (dashboardUpdateMsg.hasEntityGroupIdMSB() && dashboardUpdateMsg.hasEntityGroupIdLSB()) {
            UUID entityGroupUUID = safeGetUUID(dashboardUpdateMsg.getEntityGroupIdMSB(),
                    dashboardUpdateMsg.getEntityGroupIdLSB());
            safeAddEntityToGroup(tenantId, new EntityGroupId(entityGroupUUID), dashboardId);
        }
    }

    protected void deleteDashboard(TenantId tenantId, DashboardId dashboardId) {
        deleteDashboard(tenantId, null, dashboardId);
    }

    protected void deleteDashboard(TenantId tenantId, Edge edge, DashboardId dashboardId) {
        Dashboard dashboardById = edgeCtx.getDashboardService().findDashboardById(tenantId, dashboardId);
        if (dashboardById != null) {
            edgeCtx.getDashboardService().deleteDashboard(tenantId, dashboardId);
            pushEntityEventToRuleEngine(tenantId, edge, dashboardById, ScMsgType.ENTITY_DELETED);
        }
    }

}
