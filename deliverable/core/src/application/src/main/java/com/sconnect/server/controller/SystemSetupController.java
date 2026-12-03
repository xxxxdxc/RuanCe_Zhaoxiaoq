// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.setup.SetupInfo;
import com.sconnect.server.common.data.setup.SystemSetupRequest;
import com.sconnect.server.common.data.setup.SystemSetupState;
import com.sconnect.server.config.annotations.ApiOperation;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.setup.SystemSetupService;

@RestController
@ScCoreComponent
@RequestMapping("/api")
@RequiredArgsConstructor
public class SystemSetupController extends BaseController {

    private static final String SETUP_STATE_DESCRIPTION = "Reports what the instance still needs before it is " +
            "ready to use: an initial system administrator account, or nothing at all.";

    private final SystemSetupService systemSetupService;

    @ApiOperation(value = "Get setup state (getState)", notes = SETUP_STATE_DESCRIPTION)
    @GetMapping("/noauth/setup/state")
    public SetupInfo getState() {
        return systemSetupService.getSetupInfo();
    }

    @ApiOperation(value = "Complete setup (completeSetup)",
            notes = "Creates the initial system administrator account, optionally loading the demo data, and " +
                    "lifts the setup lock. Accepted only while the instance has no system administrator.")
    @PostMapping("/noauth/setup/complete")
    public void completeSetup(@Valid @RequestBody SystemSetupRequest request) throws SconnectException {
        if (systemSetupService.getState() != SystemSetupState.ACCOUNT_REQUIRED) {
            throw new SconnectException("This setup step is not applicable in the "
                    + systemSetupService.getState() + " state", SconnectErrorCode.BAD_REQUEST_PARAMS);
        }
        systemSetupService.completeSetup(request.getEmail(), request.getPassword(), request.isLoadDemo());
    }

}
