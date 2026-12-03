// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.exception;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.setup.SystemSetupState;

@Schema
public class SconnectSetupIncompleteResponse extends SconnectErrorResponse {

    private final SystemSetupState setupState;

    protected SconnectSetupIncompleteResponse(String message, SystemSetupState setupState, HttpStatus status) {
        super(message, SconnectErrorCode.SETUP_INCOMPLETE, status);
        this.setupState = setupState;
    }

    public static SconnectSetupIncompleteResponse of(final String message, final SystemSetupState setupState, final HttpStatus status) {
        return new SconnectSetupIncompleteResponse(message, setupState, status);
    }

    @Schema(description = "Current system setup state", example = "ACCOUNT_REQUIRED", accessMode = Schema.AccessMode.READ_ONLY)
    public SystemSetupState getSetupState() {
        return setupState;
    }

}
