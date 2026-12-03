// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.monitoring.config;

import java.util.UUID;

public interface MonitoringTarget {

    UUID getDeviceId();

    String getBaseUrl();

    default String getQueue() {
        return "Main";
    }

    boolean isCheckDomainIps();

}
