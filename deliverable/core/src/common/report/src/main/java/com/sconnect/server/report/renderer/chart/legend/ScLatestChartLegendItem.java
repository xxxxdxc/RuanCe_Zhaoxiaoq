// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart.legend;

import lombok.Data;

@Data
public class ScLatestChartLegendItem {

    private String color;
    private String label;
    private String value;
    private boolean hasValue;
    private boolean total;

}
