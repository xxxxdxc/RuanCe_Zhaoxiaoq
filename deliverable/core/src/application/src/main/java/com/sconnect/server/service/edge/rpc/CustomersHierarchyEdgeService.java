// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc;

import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;

import java.util.List;

public interface CustomersHierarchyEdgeService {

    List<EdgeId> findAllEdgesInHierarchyByCustomerId(TenantId tenantId, CustomerId customerId);

    void processEdgeChangeOwner(TenantId tenantId, EdgeId edgeId, EntityId previousOwnerId);

    List<Customer> getCustomersHierarchy(TenantId tenantId, CustomerId customerId);

}
