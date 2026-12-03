// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.entity.relation;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.relation.EntityRelation;

public interface ScEntityRelationService {

    EntityRelation save(TenantId tenantId, CustomerId customerId, EntityRelation entity, User user) throws SconnectException;

    EntityRelation delete(TenantId tenantId, CustomerId customerId, EntityRelation entity, User user) throws SconnectException;

    void deleteCommonRelations(TenantId tenantId, CustomerId customerId, EntityId entityId, User user) throws SconnectException;

}
