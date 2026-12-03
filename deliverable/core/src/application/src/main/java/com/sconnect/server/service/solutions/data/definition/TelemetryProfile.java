// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.solutions.data.definition;

import lombok.AllArgsConstructor;
import lombok.Data;
import com.sconnect.server.service.solutions.data.values.ValueStrategyDefinition;

@Data
@AllArgsConstructor
public class TelemetryProfile {

    private String key;
    private ValueStrategyDefinition valueStrategy;

}
