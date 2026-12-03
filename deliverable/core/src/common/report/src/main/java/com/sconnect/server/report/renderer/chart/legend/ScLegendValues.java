// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart.legend;

import lombok.Data;

@Data
public class ScLegendValues {

    private String min;
    private String max;
    private String avg;
    private String total;
    private String latest;

}
