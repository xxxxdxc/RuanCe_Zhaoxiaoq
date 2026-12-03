// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer;

import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.report.configuration.components.ReportComponentType;
import com.sconnect.server.common.data.report.configuration.components.SplitViewComponent;
import com.sconnect.server.common.data.report.configuration.style.VerticalAlignment;
import com.sconnect.server.report.context.ComponentData;
import com.sconnect.server.report.util.ThymeleafUtil;

import java.util.HashMap;

@Component
public class SplitViewRenderer extends ReportComponentWithLayoutRenderer<SplitViewComponent> {

    @Override
    protected String renderContent(SplitViewComponent component, ComponentData reportDataSource) {
        HashMap<String, Object> componentVariables = new HashMap<>(reportDataSource.getVariables());
        componentVariables.put("leftVerticalAlignment", resolveVerticalAlignment(component.getLeftVerticalAlignment()));
        componentVariables.put("rightVerticalAlignment", resolveVerticalAlignment(component.getRightVerticalAlignment()));
        return ThymeleafUtil.renderFromHtmlTemplate("html/components/split-view-template", componentVariables);
    }

    @Override
    public ReportComponentType getType() {
        return ReportComponentType.SPLIT_VIEW;
    }

    private String resolveVerticalAlignment(VerticalAlignment vertical) {
        return (vertical != null ? vertical : VerticalAlignment.MIDDLE).getValue();
    }

}
