// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.aspect;

import lombok.Data;

@Data
public class MethodCallStatsSnapshot {
    private final int executions;
    private final int failures;
    private final long timing;
}
