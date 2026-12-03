// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.user;

import jakarta.servlet.http.HttpServletRequest;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import com.sconnect.rule.engine.api.MailService;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.UserActivationLink;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.security.Authority;
import com.sconnect.server.common.data.security.UserCredentials;
import com.sconnect.server.dao.user.UserService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;
import com.sconnect.server.service.security.system.SystemSecurityService;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
@ScCoreComponent
@AllArgsConstructor
@Slf4j
public class DefaultUserService extends AbstractScEntityService implements ScUserService {

    private final UserService userService;
    private final MailService mailService;
    private final SystemSecurityService systemSecurityService;

    @Override
    public User save(TenantId tenantId, CustomerId customerId, Authority authority, User scUser, boolean sendActivationMail,
                     HttpServletRequest request, EntityGroup entityGroup, User user) throws SconnectException {
        return save(tenantId, customerId, authority, scUser,
                sendActivationMail, request, entityGroup != null ? Collections.singletonList(entityGroup) : null, user);
    }

    @Override
    public User save(TenantId tenantId, CustomerId customerId, Authority authority, User scUser, boolean sendActivationMail,
                     HttpServletRequest request, List<EntityGroup> entityGroups, User user) throws SconnectException {
        ActionType actionType = scUser.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        try {
            boolean sendEmail = scUser.getId() == null && sendActivationMail;
            User savedUser = checkNotNull(userService.saveUser(tenantId, scUser));

            // Sys Admins do not have entity groups
            if (!scUser.isSystemAdmin()) {
                // Add Tenant Admins to 'Tenant Administrators' user group if created by Sys Admin
                if (scUser.getId() == null && authority == Authority.SYS_ADMIN) {
                    EntityGroup admins = entityGroupService.findOrCreateTenantAdminsGroup(savedUser.getTenantId());
                    entityGroupService.addEntityToEntityGroup(savedUser.getTenantId(), admins.getId(), savedUser.getId());
                    logEntityActionService.logEntityAction(tenantId, savedUser.getId(), savedUser, customerId,
                            ActionType.ADDED_TO_ENTITY_GROUP, user);
                } else if (!CollectionUtils.isEmpty(entityGroups) && scUser.getId() == null) {
                    for (EntityGroup entityGroup : entityGroups) {
                        entityGroupService.addEntityToEntityGroup(savedUser.getTenantId(), entityGroup.getId(), savedUser.getId());
                        logEntityActionService.logEntityAction(tenantId, savedUser.getId(), savedUser, customerId,
                                ActionType.ADDED_TO_ENTITY_GROUP, user, savedUser.getId().toString(), entityGroup.getId().toString(), entityGroup.getName());
                    }
                }
            }

            if (sendEmail) {
                UserActivationLink activationLink = getActivationLink(tenantId, customerId, authority, savedUser.getId(), request);
                try {
                    mailService.sendActivationEmail(tenantId, activationLink.value(), activationLink.ttlMs(), savedUser.getEmail());
                } catch (SconnectException e) {
                    userService.deleteUser(tenantId, savedUser);
                    throw new SconnectException("Couldn't send user activation email", SconnectErrorCode.GENERAL);
                }
            }
            logEntityActionService.logEntityAction(tenantId, savedUser.getId(), savedUser, customerId, actionType, user);
            return savedUser;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.USER), scUser, actionType, user, e);
            throw e;
        }
    }

    @Override
    public void delete(TenantId tenantId, CustomerId customerId, User user, User responsibleUser) throws SconnectException {
        ActionType actionType = ActionType.DELETED;
        UserId userId = user.getId();

        try {
            userService.deleteUser(tenantId, user);
            logEntityActionService.logEntityAction(tenantId, userId, user, customerId, actionType, responsibleUser, customerId.toString());
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.USER),
                    actionType, responsibleUser, e, userId.toString());
            throw e;
        }
    }

    @Override
    public UserActivationLink getActivationLink(TenantId tenantId, CustomerId customerId, Authority authority, UserId userId, HttpServletRequest request) throws SconnectException {
        UserCredentials userCredentials = userService.findUserCredentialsByUserId(tenantId, userId);
        if (!userCredentials.isEnabled() && userCredentials.getActivateToken() != null) {
            userCredentials = userService.checkUserActivationToken(tenantId, userCredentials);
            String baseUrl = systemSecurityService.getBaseUrl(authority, tenantId, customerId, request);
            String link = baseUrl + "/api/noauth/activate?activateToken=" + userCredentials.getActivateToken();
            return new UserActivationLink(link, userCredentials.getActivationTokenTtl());
        } else {
            throw new SconnectException("User is already activated!", SconnectErrorCode.BAD_REQUEST_PARAMS);
        }
    }

}
