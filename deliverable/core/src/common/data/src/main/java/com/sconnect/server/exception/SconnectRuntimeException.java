// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.exception;

import com.sconnect.server.common.data.exception.SconnectErrorCode;

public class SconnectRuntimeException extends RuntimeException {

    private SconnectErrorCode errorCode;

    public SconnectRuntimeException() {
        super();
    }

    public SconnectRuntimeException(SconnectErrorCode errorCode) {
        this.errorCode = errorCode;
    }

    public SconnectRuntimeException(String message, SconnectErrorCode errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    public SconnectRuntimeException(String message, Throwable cause, SconnectErrorCode errorCode) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public SconnectRuntimeException(Throwable cause, SconnectErrorCode errorCode) {
        super(cause);
        this.errorCode = errorCode;
    }

    public SconnectErrorCode getErrorCode() {
        return errorCode;
    }

}
