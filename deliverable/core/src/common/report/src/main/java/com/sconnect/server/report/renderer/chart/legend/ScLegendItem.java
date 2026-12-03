// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart.legend;

import lombok.Data;
import org.jfree.chart.LegendItem;

@Data
public class ScLegendItem {

    private final LegendItem legendItem;
    private final ScLegendValues legendValues;

    public ScLegendItem(LegendItem legendItem, ScLegendValues legendValues) {
        this.legendItem = legendItem;
        this.legendValues = legendValues;
    }

}
