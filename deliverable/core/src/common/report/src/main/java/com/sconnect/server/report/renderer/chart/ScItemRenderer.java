// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart;

import com.sconnect.server.report.renderer.chart.legend.ScLegendItem;
import com.sconnect.server.report.renderer.chart.legend.ScLegendValuesRequest;
import com.sconnect.server.report.renderer.chart.legend.ScSeriesLegendValuesGenerator;

public interface ScItemRenderer {

    ScLegendItem getScLegendItem(ScLegendValuesRequest request, int datasetIndex, int series);

    ScSeriesLegendValuesGenerator getScSeriesLegendValuesGenerator();

    void setScSeriesLegendValuesGenerator(ScSeriesLegendValuesGenerator seriesLegendValuesGenerator);

}
