// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.user;

import jakarta.servlet.http.HttpServletRequest;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.UserActivationLink;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.security.Authority;

import java.util.List;

public interface ScUserService {

    User save(TenantId tenantId, CustomerId customerId, Authority authority, User scUser,
              boolean sendActivationMail, HttpServletRequest request,
              EntityGroup entityGroup, User user) throws SconnectException;

    User save(TenantId tenantId, CustomerId customerId, Authority authority, User scUser,
              boolean sendActivationMail, HttpServletRequest request,
              List<EntityGroup> entityGroups, User user) throws SconnectException;

    void delete(TenantId tenantId, CustomerId customerId, User user, User responsibleUser) throws SconnectException;

    UserActivationLink getActivationLink(TenantId tenantId, CustomerId customerId, Authority authority, UserId userId, HttpServletRequest request) throws SconnectException;

}
