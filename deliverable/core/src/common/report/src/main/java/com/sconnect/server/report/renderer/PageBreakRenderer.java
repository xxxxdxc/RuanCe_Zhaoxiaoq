// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer;

import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.report.configuration.components.PageBreakComponent;
import com.sconnect.server.common.data.report.configuration.components.ReportComponentType;
import com.sconnect.server.report.context.ComponentData;


@Component
public class PageBreakRenderer implements PdfReportComponentRenderer<PageBreakComponent> {

    @Override
    public String render(PageBreakComponent component, ComponentData reportDataSource) {
        return "<div class=\"page-break\"></div>";
    }

    @Override
    public ReportComponentType getType() {
        return ReportComponentType.PAGE_BREAK;
    }

}
