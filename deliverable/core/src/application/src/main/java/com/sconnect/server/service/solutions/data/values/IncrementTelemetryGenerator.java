// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.solutions.data.values;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sconnect.server.service.solutions.data.definition.TelemetryProfile;

import static com.sconnect.server.service.solutions.data.values.GeneratorTools.randomDouble;

public class IncrementTelemetryGenerator extends IncDecTelemetryGenerator<IncrementValueStrategyDefinition> {

    public IncrementTelemetryGenerator(TelemetryProfile telemetryProfile) {
        super(telemetryProfile);
    }

    @Override
    public void addValue(long ts, ObjectNode values) {
        double step = randomDouble(strategy.getMinIncrement(), strategy.getMaxIncrement());
        double newValue = value + step;
        value = Math.min(newValue, endValue);
        put(values, value);
    }
}
