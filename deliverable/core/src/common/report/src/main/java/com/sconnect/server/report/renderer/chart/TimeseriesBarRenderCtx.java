// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.report.configuration.chart.TimeSeriesChartNoAggregationBarWidthStrategy;

@Data
@Builder
public class TimeseriesBarRenderCtx {

    private double barGap;
    private double intervalGap;
    private TimeSeriesChartNoAggregationBarWidthStrategy noAggregationBarWidthStrategy;
    private boolean noAggregationWidthRelative;
    private double noAggregationWidth;
    private long timeWindow;
    private boolean noAggregation;

}
