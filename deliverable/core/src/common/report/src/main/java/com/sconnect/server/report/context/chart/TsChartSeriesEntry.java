// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.context.chart;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.report.configuration.timewindow.TimeIntervalCalculator;

@Data
@RequiredArgsConstructor
public class TsChartSeriesEntry {

    private final long ts;
    private final TimeIntervalCalculator.TimeRange interval;
    private final String value;
    private final Double doubleValue;

}
