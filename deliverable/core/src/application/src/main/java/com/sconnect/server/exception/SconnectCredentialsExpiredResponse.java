// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.exception;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;
import com.sconnect.server.common.data.exception.SconnectErrorCode;

@Schema
public class SconnectCredentialsExpiredResponse extends SconnectErrorResponse {

    private final String resetToken;

    protected SconnectCredentialsExpiredResponse(String message, String resetToken) {
        super(message, SconnectErrorCode.CREDENTIALS_EXPIRED, HttpStatus.UNAUTHORIZED);
        this.resetToken = resetToken;
    }

    public static SconnectCredentialsExpiredResponse of(final String message, final String resetToken) {
        return new SconnectCredentialsExpiredResponse(message, resetToken);
    }

    @Schema(description = "Password reset token", accessMode = Schema.AccessMode.READ_ONLY)
    public String getResetToken() {
        return resetToken;
    }
}
