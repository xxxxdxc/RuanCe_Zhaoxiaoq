// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.trendz;

import lombok.Getter;

@Getter
public enum TrendzSynchronizationResultType {

    SYNC_NOT_INITIALIZED("Trendz synchronization is not initialized."),

    SYNC_COMPLETED("Synchronization completed successfully."),

    SYNC_DISABLED("Synchronization is disabled by Trendz configuration."),

    TRENDZ_UNSUPPORTED_VERSION("Trendz version is not supported."),

    TRENDZ_AUTH_INVALID("Trendz authentication failed. Invalid or missing Trendz API key."),

    TRENDZ_URL_UNREACHABLE("Provided Trendz URL is not reachable."),

    SC_URL_MISMATCH("Provided SConnect URL does not match the one stored in SConnect."),

    SC_URL_UNREACHABLE("SConnect URL is not reachable."),

    SC_AUTH_INVALID("SConnect authentication failed. Invalid API key."),

    SYNC_INTERNAL_ERROR("Unexpected internal synchronization error.");

    private final String message;

    TrendzSynchronizationResultType(String message) {
        this.message = message;
    }

}
