// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.user;

import com.sconnect.server.common.data.UserInfo;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;

import java.util.UUID;

public interface UserInfoDao extends Dao<UserInfo> {

    PageData<UserInfo> findUsersByTenantId(UUID tenantId, PageLink pageLink);

    PageData<UserInfo> findTenantUsersByTenantId(UUID tenantId, PageLink pageLink);

    PageData<UserInfo> findUsersByTenantIdAndCustomerId(UUID tenantId, UUID customerId, PageLink pageLink);

    PageData<UserInfo> findUsersByTenantIdAndCustomerIdIncludingSubCustomers(UUID tenantId, UUID customerId, PageLink pageLink);

}
