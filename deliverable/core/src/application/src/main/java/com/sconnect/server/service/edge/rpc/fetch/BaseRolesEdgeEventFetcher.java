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
import com.sconnect.server.common.data.role.Role;
import com.sconnect.server.dao.role.RoleService;

@AllArgsConstructor
@Slf4j
public abstract class BaseRolesEdgeEventFetcher extends BasePageableEdgeEventFetcher<Role> {

    protected final RoleService roleService;

    @Override
    EdgeEvent constructEdgeEvent(TenantId tenantId, Edge edge, Role role) {
        return EdgeUtils.constructEdgeEvent(tenantId, edge.getId(), EdgeEventType.ROLE,
                EdgeEventActionType.ADDED, role.getId(), null);
    }
}
