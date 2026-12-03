// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.security.permission;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.HasName;
import com.sconnect.server.common.data.TenantEntity;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.group.EntityGroupInfo;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.menu.CustomMenuInfo;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.security.Authority;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
public class DefaultAccessControlService implements AccessControlService {

    private static final String YOU_DON_T_HAVE_PERMISSION_TO_PERFORM_THIS_OPERATION = "You don't have permission to perform this operation!";

    private final Map<Authority, Permissions> authorityPermissions = new HashMap<>();

    public DefaultAccessControlService(SysAdminPermissions sysAdminPermissions,
                                       TenantAdminPermissions tenantAdminPermissions,
                                       CustomerUserPermissions customerUserPermissions,
                                       MfaConfigurationPermissions mfaConfigurationPermissions) {
        authorityPermissions.put(Authority.SYS_ADMIN, sysAdminPermissions);
        authorityPermissions.put(Authority.TENANT_ADMIN, tenantAdminPermissions);
        authorityPermissions.put(Authority.CUSTOMER_USER, customerUserPermissions);
        authorityPermissions.put(Authority.MFA_CONFIGURATION_TOKEN, mfaConfigurationPermissions);
    }

    @Override
    public void checkPermission(SecurityUser user, Resource resource, Operation operation) throws SconnectException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), resource, true);
        if (!permissionChecker.hasPermission(user, resource, operation)) {
            genericOperationPermissionDenied(resource, operation);
        }
    }

    @Override
    public boolean hasPermission(SecurityUser user, Resource resource, Operation operation) throws SconnectException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), resource, false);
        if (permissionChecker != null) {
            return permissionChecker.hasPermission(user, resource, operation);
        }
        return false;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <I extends EntityId, T extends TenantEntity> void checkPermission(SecurityUser user, Resource resource,
                                                                             Operation operation, I entityId, T entity) throws SconnectException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), resource, true);
        if (!permissionChecker.hasPermission(user, operation, entityId, entity)) {
            entityOperationPermissionDenied(resource, operation, entityId, entity);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <I extends EntityId, T extends TenantEntity> void checkPermission(SecurityUser user, Resource resource, Operation operation, I entityId, T entity, EntityGroupId entityGroupId) throws SconnectException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), resource, true);
        if (!permissionChecker.hasPermission(user, operation, entityId, entity, entityGroupId)) {
            entityOperationPermissionDenied(resource, operation, entityId, entity);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <I extends EntityId, T extends TenantEntity> boolean hasPermission(SecurityUser user, Resource resource, Operation operation, I entityId, T entity) throws SconnectException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), resource, false);
        if (permissionChecker != null) {
            return permissionChecker.hasPermission(user, operation, entityId, entity);
        }
        return false;
    }

    @Override
    public void checkEntityGroupPermission(SecurityUser user, Operation operation, EntityGroup entityGroup) throws SconnectException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), Resource.groupResourceFromGroupType(entityGroup.getType()), true);
        if (!permissionChecker.hasEntityGroupPermission(user, operation, entityGroup)) {
            entityGroupOperationPermissionDenied(operation, entityGroup);
        }
    }

    @Override
    public void checkEntityGroupInfoPermission(SecurityUser user, Operation operation, EntityGroupInfo entityGroup) throws SconnectException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), Resource.groupResourceFromGroupType(entityGroup.getType()), true);
        if (!permissionChecker.hasEntityGroupInfoPermission(user, operation, entityGroup)) {
            entityGroupOperationPermissionDenied(operation, entityGroup);
        }
    }

    @Override
    public void checkCustomMenuPermission(SecurityUser user, Operation operation, CustomMenuInfo customMenu) throws SconnectException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), Resource.CUSTOM_MENU, true);
        if (!permissionChecker.hasCustomMenuPermission(user, operation, customMenu)) {
            customMenuOperationPermissionDenied(operation, customMenu);
        }
    }

    @Override
    public boolean hasEntityGroupPermission(SecurityUser user, Operation operation, EntityGroup entityGroup) throws SconnectException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), Resource.groupResourceFromGroupType(entityGroup.getType()), false);
        if (permissionChecker != null) {
            return permissionChecker.hasEntityGroupPermission(user, operation, entityGroup);
        }
        return false;
    }

    @Override
    public boolean hasEntityGroupInfoPermission(SecurityUser user, Operation operation, EntityGroupInfo entityGroup) throws SconnectException {
        PermissionChecker permissionChecker = getPermissionChecker(user.getAuthority(), Resource.groupResourceFromGroupType(entityGroup.getType()), false);
        if (permissionChecker != null) {
            return permissionChecker.hasEntityGroupInfoPermission(user, operation, entityGroup);
        }
        return false;
    }

    private PermissionChecker getPermissionChecker(Authority authority, Resource resource, boolean throwException) throws SconnectException {
        Permissions permissions = authorityPermissions.get(authority);
        if (permissions == null) {
            if (throwException) {
                permissionDenied();
            } else {
                return null;
            }
        }
        Optional<PermissionChecker> permissionChecker = permissions.getPermissionChecker(resource);
        if (permissionChecker.isEmpty()) {
            if (throwException) {
                permissionDenied();
            } else {
                return null;
            }
        }
        return permissionChecker.get();
    }

    private void permissionDenied() throws SconnectException {
        throw new SconnectException(YOU_DON_T_HAVE_PERMISSION_TO_PERFORM_THIS_OPERATION,
                SconnectErrorCode.PERMISSION_DENIED);
    }

    private void genericOperationPermissionDenied(Resource resource, Operation operation) throws SconnectException {
        throw new SconnectException("You don't have permission to perform '" + operation + "' operation with '" + resource + "' resource!",
                SconnectErrorCode.PERMISSION_DENIED);
    }

    private <I extends EntityId, T extends TenantEntity> void entityOperationPermissionDenied(Resource resource, Operation operation, I entityId, T entity) throws SconnectException {
        EntityType entityType = entity != null ? entity.getEntityType() : entityId.getEntityType();
        String message = "You don't have permission to perform '" + operation + "' operation with " + entityType;
        if (entity instanceof HasName) {
            message += " '" + ((HasName) entity).getName() + "'";
        }
        message += "!";
        throw new SconnectException(message,
                SconnectErrorCode.PERMISSION_DENIED);
    }

    private void entityGroupOperationPermissionDenied(Operation operation, EntityGroup entityGroup) throws SconnectException {
        throw new SconnectException("You don't have permission to perform '" + operation + "' operation with " + entityGroup.getType() + " group '" + entityGroup.getName() + "'!",
                SconnectErrorCode.PERMISSION_DENIED);
    }

    private void customMenuOperationPermissionDenied(Operation operation, CustomMenuInfo customMenuInfo) throws SconnectException {
        throw new SconnectException("You don't have permission to perform '" + operation + "' operation with custom menu '" + customMenuInfo.getName() + "'!",
                SconnectErrorCode.PERMISSION_DENIED);
    }

}
