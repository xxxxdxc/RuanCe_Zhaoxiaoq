// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.menu;

import com.sconnect.server.common.data.CustomMenuDeleteResult;
import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomMenuId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.menu.CMAssigneeType;
import com.sconnect.server.common.data.menu.CMScope;
import com.sconnect.server.common.data.menu.CustomMenu;
import com.sconnect.server.common.data.menu.CustomMenuConfig;
import com.sconnect.server.common.data.menu.CustomMenuFilter;
import com.sconnect.server.common.data.menu.CustomMenuInfo;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface CustomMenuService {

    CustomMenu createCustomMenu(CustomMenuInfo customMenuInfo, List<EntityId> assignToList, boolean force) throws SconnectException;

    CustomMenu updateCustomMenu(CustomMenu customMenu, boolean force) throws SconnectException;

    void updateAssigneeList(CustomMenu oldCustomMenu, CMAssigneeType newAssigneeType, List<EntityId> newAssignToList, String[] newUserGroupNames, boolean force) throws SconnectException;

    PageData<CustomMenu> findCustomMenusByTenantId(TenantId tenantId, PageLink pageLink);

    CustomMenuInfo findCustomMenuInfoById(TenantId tenantId, CustomMenuId customMenuId);

    CustomMenu findCustomMenuById(TenantId tenantId, CustomMenuId customMenuId);

    PageData<CustomMenuInfo> findCustomMenuInfos(TenantId tenantId, CustomMenuFilter customMenuFilter, PageLink pageLink);

    CustomMenuConfig findSystemAdminCustomMenuConfig();

    CustomMenuConfig findTenantUserCustomMenuConfig(TenantId tenantId, UserId id);

    CustomMenuConfig findCustomerUserCustomMenuConfig(TenantId tenantId, CustomerId customerId, UserId userId);

    CustomMenu findDefaultCustomMenuByScope(TenantId tenantId, CustomerId customerId, CMScope scope);

    List<EntityInfo> findCustomMenuAssigneeList(CustomMenuInfo customMenuInfo);

    Optional<CustomMenu> findFirstByScopeAndUserGroupNames(TenantId tenantId, CustomerId customerId, CMScope scope, Set<String> userGroupNames);

    CustomMenuDeleteResult deleteCustomMenu(CustomMenu customMenu, boolean force);

    void deleteByTenantId(TenantId tenantId);

}
