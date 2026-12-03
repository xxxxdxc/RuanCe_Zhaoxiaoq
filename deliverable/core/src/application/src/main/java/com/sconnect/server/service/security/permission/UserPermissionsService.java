// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.security.permission;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.permission.GroupPermission;
import com.sconnect.server.common.data.permission.MergedUserPermissions;
import com.sconnect.server.common.data.role.Role;


public interface UserPermissionsService {

    MergedUserPermissions getMergedPermissions(User user, boolean isPublic) throws SconnectException;

    void onRoleUpdated(Role role) throws SconnectException;

    void onGroupPermissionUpdated(GroupPermission groupPermission) throws SconnectException;

    void onGroupPermissionDeleted(GroupPermission groupPermission) throws SconnectException;

    void onUserUpdatedOrRemoved(User user) throws SconnectException;

}
