// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.entity.group;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.group.EntityGroupInfo;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;

public interface ScEntityGroupService {

    EntityGroupInfo save(TenantId tenantId, EntityId parentEntityId, EntityGroup entity, User currentUser) throws Exception;

    void delete(TenantId tenantId, EntityGroup entityGroup, User user) throws SconnectException;

    EntityId makePublic(TenantId tenantId, EntityGroup entityGroup, User user) throws SconnectException;

    void makePrivate(TenantId tenantId, EntityGroup entityGroup, User user) throws SconnectException;
}
