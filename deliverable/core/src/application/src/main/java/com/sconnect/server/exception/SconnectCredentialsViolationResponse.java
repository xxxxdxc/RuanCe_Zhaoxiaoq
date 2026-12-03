// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.exception;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;
import com.sconnect.server.common.data.exception.SconnectErrorCode;

@Schema
public class SconnectCredentialsViolationResponse extends SconnectErrorResponse {

    protected SconnectCredentialsViolationResponse(String message) {
        super(message, SconnectErrorCode.PASSWORD_VIOLATION, HttpStatus.UNAUTHORIZED);
    }

    public static SconnectCredentialsViolationResponse of(final String message) {
        return new SconnectCredentialsViolationResponse(message);
    }

}
