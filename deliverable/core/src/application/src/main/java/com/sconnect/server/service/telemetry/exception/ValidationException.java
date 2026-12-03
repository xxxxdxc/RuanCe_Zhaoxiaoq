// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.telemetry.exception;

import com.sconnect.server.service.security.ValidationResultCode;

public abstract class ValidationException extends Exception {

    public ValidationException(String message) {
        super(message);
    }

    public abstract ValidationResultCode getValidationResultCode();

}
