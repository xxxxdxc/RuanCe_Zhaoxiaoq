// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.setup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.security.Authority;
import com.sconnect.server.common.data.setup.SetupInfo;
import com.sconnect.server.common.data.setup.SystemSetupState;
import com.sconnect.server.dao.user.UserService;

@Service
@Slf4j
@RequiredArgsConstructor
public class DefaultSystemSetupService implements SystemSetupService {

    private final UserService userService;
    private final SetupDataService setupDataService;

    private volatile boolean sysAdminExists;

    @Override
    public SystemSetupState getState() {
        return hasSysAdmin() ? SystemSetupState.READY : SystemSetupState.ACCOUNT_REQUIRED;
    }

    @Override
    public SetupInfo getSetupInfo() {
        return new SetupInfo(getState());
    }

    @Override
    public void completeSetup(String email, String password, boolean loadDemo) {
        synchronized (this) {
            if (hasSysAdmin()) {
                throw new IllegalStateException("This setup step is not applicable in the " + getState() + " state");
            }
            setupDataService.createSysAdmin(email, password);
            sysAdminExists = true;
        }
        if (loadDemo) {
            try {
                setupDataService.loadDemoData();
            } catch (Exception e) {
                log.error("Failed to load the demo data. The system setup itself is complete.", e);
            }
        }
    }

    private boolean hasSysAdmin() {
        if (sysAdminExists) {
            return true;
        }
        PageData<User> users = userService.findUsersByTenantId(TenantId.SYS_TENANT_ID, new PageLink(1024));
        boolean exists = users.getData().stream()
                .anyMatch(user -> Authority.SYS_ADMIN.equals(user.getAuthority()));
        if (exists) {
            sysAdminExists = true;
        }
        return exists;
    }

}
