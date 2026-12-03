// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.telemetry;

public class ScMinAggFunction extends ScBaseAggFunction {

    private double min = Double.MAX_VALUE;

    @Override
    protected void doUpdate(double value) {
        if (value < min) {
            min = value;
        }
    }

    @Override
    protected double prepareResult() {
        return min;
    }

}
