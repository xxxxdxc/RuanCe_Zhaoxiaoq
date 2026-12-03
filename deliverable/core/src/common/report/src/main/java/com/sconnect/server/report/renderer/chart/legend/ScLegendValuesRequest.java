// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart.legend;

import lombok.Data;

@Data
public class ScLegendValuesRequest {

    private boolean min;
    private boolean max;
    private boolean avg;
    private boolean total;
    private boolean latest;

}
