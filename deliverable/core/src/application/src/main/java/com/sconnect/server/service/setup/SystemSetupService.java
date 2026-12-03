// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.setup;

import com.sconnect.server.common.data.setup.SetupInfo;
import com.sconnect.server.common.data.setup.SystemSetupState;

public interface SystemSetupService {

    SystemSetupState getState();

    SetupInfo getSetupInfo();

    void completeSetup(String email, String password, boolean loadDemo);

}
