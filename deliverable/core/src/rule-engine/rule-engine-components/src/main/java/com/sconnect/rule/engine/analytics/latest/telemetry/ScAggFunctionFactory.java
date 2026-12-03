// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.telemetry;

import com.sconnect.rule.engine.analytics.incoming.MathFunction;

public final class ScAggFunctionFactory {

    private ScAggFunctionFactory() {}

    public static ScAggFunction createAggFunction(MathFunction mathFunction) {
        return switch (mathFunction) {
            case MIN -> new ScMinAggFunction();
            case MAX -> new ScMaxAggFunction();
            case SUM -> new ScSumAggFunction();
            case AVG -> new ScAvgAggFunction();
            case COUNT -> new ScCountAggFunction();
            case COUNT_UNIQUE -> new ScCountUniqueAggFunction();
        };
    }

}
