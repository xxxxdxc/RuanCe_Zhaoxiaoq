// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.monitoring.config.transport;

import lombok.Data;
import com.sconnect.monitoring.config.MonitoringConfig;

import java.util.List;

@Data
public abstract class TransportMonitoringConfig implements MonitoringConfig<TransportMonitoringTarget> {

    private List<TransportMonitoringTarget> targets;
    private int requestTimeoutMs;

    public abstract TransportType getTransportType();

}
