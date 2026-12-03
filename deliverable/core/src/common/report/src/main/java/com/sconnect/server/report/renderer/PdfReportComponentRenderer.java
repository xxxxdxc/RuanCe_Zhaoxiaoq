// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer;

import com.sconnect.server.common.data.report.configuration.components.ReportComponent;
import com.sconnect.server.common.data.report.configuration.components.ReportComponentType;
import com.sconnect.server.report.context.ComponentData;

public interface PdfReportComponentRenderer<C extends ReportComponent> {

    String render(C component, ComponentData reportDataSource);

    ReportComponentType getType();

}
