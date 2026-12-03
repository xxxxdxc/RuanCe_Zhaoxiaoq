// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.telemetry;

public class ScMaxAggFunction extends ScBaseAggFunction {

    private double max = -Double.MAX_VALUE;

    @Override
    protected void doUpdate(double value) {
        if (value > max) {
            max = value;
        }
    }

    @Override
    protected double prepareResult() {
        return max;
    }

}
