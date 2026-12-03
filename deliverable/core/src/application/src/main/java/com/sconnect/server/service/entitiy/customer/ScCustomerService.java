// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.customer;

import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.NameConflictStrategy;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.service.entitiy.SimpleScEntityService;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.List;

public interface ScCustomerService extends SimpleScEntityService<Customer> {

    Customer save(Customer customer, List<EntityGroup> entityGroups, NameConflictStrategy nameConflictStrategy, SecurityUser user) throws Exception;

}
