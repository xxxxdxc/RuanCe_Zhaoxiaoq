// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart.legend;

import org.jfree.data.xy.XYDataset;

public interface ScSeriesLegendValuesGenerator {

    ScLegendValues generateLegendValues(ScLegendValuesRequest request, XYDataset dataset, int series);

}
