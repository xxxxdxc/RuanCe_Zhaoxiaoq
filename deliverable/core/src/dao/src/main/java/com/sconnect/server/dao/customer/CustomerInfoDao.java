// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.customer;

import com.sconnect.server.common.data.CustomerInfo;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;

import java.util.UUID;

public interface CustomerInfoDao extends Dao<CustomerInfo> {

    PageData<CustomerInfo> findCustomersByTenantId(UUID tenantId, PageLink pageLink);

    PageData<CustomerInfo> findTenantCustomersByTenantId(UUID tenantId, PageLink pageLink);

    PageData<CustomerInfo> findCustomersByTenantIdAndCustomerId(UUID tenantId, UUID customerId, PageLink pageLink);

    PageData<CustomerInfo> findCustomersByTenantIdAndCustomerIdIncludingSubCustomers(UUID tenantId, UUID customerId, PageLink pageLink);

}
