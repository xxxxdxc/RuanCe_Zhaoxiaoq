// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.menu;

import com.sconnect.server.common.data.id.CustomMenuId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.menu.CMScope;
import com.sconnect.server.common.data.menu.CustomMenu;
import com.sconnect.server.common.data.menu.CustomMenuFilter;
import com.sconnect.server.common.data.menu.CustomMenuInfo;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;

import java.util.Optional;
import java.util.Set;


public interface CustomMenuDao extends Dao<CustomMenu> {

    CustomMenuInfo findInfoById(CustomMenuId customMenuId);

    PageData<CustomMenuInfo> findInfosByFilter(TenantId tenantId, CustomMenuFilter customMenuFilter, PageLink pageLink);

    CustomMenu findDefaultMenuByScope(TenantId tenantId, CustomerId customerId, CMScope scope);

    void removeByTenantId(TenantId tenantId);

    PageData<CustomMenu> findByTenantId(TenantId tenantId, PageLink pageLink);

    Optional<CustomMenu> findFirstByScopeAndUserGroupNames(TenantId tenantId, CustomerId customerId, CMScope scope, Set<String> userGroupNames);
}
