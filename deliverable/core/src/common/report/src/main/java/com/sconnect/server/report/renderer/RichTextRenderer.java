// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer;

import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.report.configuration.components.ReportComponentType;
import com.sconnect.server.common.data.report.configuration.components.RichTextComponent;
import com.sconnect.server.report.context.ComponentData;
import com.sconnect.server.report.util.ThymeleafUtil;

@Component
public class RichTextRenderer extends ReportComponentWithLayoutRenderer<RichTextComponent> {

    @Override
    protected String renderContent(RichTextComponent richTextComponent, ComponentData reportDataSource) {
        return ThymeleafUtil.renderFromTextString(richTextComponent.getValue(), reportDataSource.getVariables());
    }

    @Override
    public ReportComponentType getType() {
        return ReportComponentType.RICH_TEXT;
    }

}
