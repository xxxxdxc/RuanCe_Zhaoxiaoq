// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.monitoring.config;

import java.util.List;

public interface MonitoringConfig<T extends MonitoringTarget> {

    List<T> getTargets();

}
