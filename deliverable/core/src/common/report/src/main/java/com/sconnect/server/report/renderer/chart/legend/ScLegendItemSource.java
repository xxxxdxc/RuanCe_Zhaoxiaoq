// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart.legend;

import java.util.List;

public interface ScLegendItemSource {

    List<ScLegendItem> getScLegendItems(ScLegendValuesRequest request);

}
