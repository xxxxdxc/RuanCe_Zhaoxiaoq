// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.security.permission;

import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.service.security.model.SecurityUser;

@Component
public class MfaConfigurationPermissions extends AbstractPermissions {

    public MfaConfigurationPermissions() {
        super();
        put(Resource.PROFILE, profilePermissionChecker);
    }

    private static final PermissionChecker<UserId, User> profilePermissionChecker = new PermissionChecker<>() {

        @Override
        public boolean hasPermission(SecurityUser user, Resource resource, Operation operation) {
            if (user.isSystemAdmin()) {
                return true;
            } else {
                return user.getUserPermissions().hasGenericPermission(resource, operation);
            }
        }

    };

}
