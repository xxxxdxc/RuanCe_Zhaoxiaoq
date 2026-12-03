// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data;

public enum ApiUsageStateValue {

    ENABLED, WARNING, DISABLED;


    public static ApiUsageStateValue toMoreRestricted(ApiUsageStateValue a, ApiUsageStateValue b) {
        return a.ordinal() > b.ordinal() ? a : b;
    }
}
