// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.fetch;

import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.role.Role;
import com.sconnect.server.dao.role.RoleService;

public class SysAdminRolesEdgeEventFetcher extends BaseRolesEdgeEventFetcher {

    public SysAdminRolesEdgeEventFetcher(RoleService roleService) {
        super(roleService);
    }

    @Override
    PageData<Role> fetchEntities(TenantId tenantId, Edge edge, PageLink pageLink) {
        return roleService.findRolesByTenantId(TenantId.SYS_TENANT_ID, pageLink);
    }

}
