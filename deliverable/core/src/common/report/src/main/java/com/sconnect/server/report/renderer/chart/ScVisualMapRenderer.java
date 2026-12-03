// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart;

import java.awt.Paint;

public interface ScVisualMapRenderer {

    int getAreaPass();

    int getItemPass();

    void setCurrentVisualMapPaint(Paint paint);

    void setCurrentVisualMapFillPaint(Paint fillPaint);

    void setVisualMap(ScVisualMap visualMap);

}
