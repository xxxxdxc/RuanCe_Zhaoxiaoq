// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.exception;

import lombok.Getter;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.setup.SystemSetupState;

/**
 * Thrown while the first-time setup of the instance is not complete and the management plane is therefore locked.
 * Carries the current {@link SystemSetupState} so the activation UI knows which setup step to render.
 */
@Getter
public class SystemSetupIncompleteException extends SconnectRuntimeException {

    private final SystemSetupState setupState;

    public SystemSetupIncompleteException(SystemSetupState setupState) {
        super(messageFor(setupState), SconnectErrorCode.SETUP_INCOMPLETE);
        this.setupState = setupState;
    }

    private static String messageFor(SystemSetupState setupState) {
        return "System setup is not complete";
    }

}
