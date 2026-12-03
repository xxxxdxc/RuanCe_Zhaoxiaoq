// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf.ctx.state.aggregation.function;

import com.sconnect.server.common.data.cf.configuration.aggregation.AggFunction;
import com.sconnect.common.util.NumberUtils;

public class MaxAggEntry extends BaseAggEntry {

    private double max = Double.MIN_VALUE;

    @Override
    protected void doUpdate(double value) {
        if (value > max) {
            max = value;
        }
    }

    @Override
    protected Object prepareResult(Integer precision) {
        return NumberUtils.roundResult(max, precision);
    }

    @Override
    public AggFunction getType() {
        return AggFunction.MAX;
    }
}
