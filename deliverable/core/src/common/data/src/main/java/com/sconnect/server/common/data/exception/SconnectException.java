// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.exception;

public class SconnectException extends Exception {

    private static final long serialVersionUID = 1L;

    private SconnectErrorCode errorCode;

    public SconnectException() {
        super();
    }

    public SconnectException(SconnectErrorCode errorCode) {
        this.errorCode = errorCode;
    }

    public SconnectException(String message, SconnectErrorCode errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    public SconnectException(String message, Throwable cause, SconnectErrorCode errorCode) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public SconnectException(Throwable cause, SconnectErrorCode errorCode) {
        super(cause);
        this.errorCode = errorCode;
    }

    public SconnectErrorCode getErrorCode() {
        return errorCode;
    }

}
