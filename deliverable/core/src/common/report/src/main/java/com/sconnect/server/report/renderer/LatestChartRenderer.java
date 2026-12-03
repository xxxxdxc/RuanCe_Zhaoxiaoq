// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer;

import org.jfree.chart.JFreeChart;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.report.configuration.chart.ReportBarChartSettings;
import com.sconnect.server.common.data.report.configuration.chart.ReportDoughnutChartSettings;
import com.sconnect.server.common.data.report.configuration.chart.ReportPieChartSettings;
import com.sconnect.server.common.data.report.configuration.components.LatestChartComponent;
import com.sconnect.server.common.data.report.configuration.components.ReportComponentType;
import com.sconnect.server.report.context.ComponentData;
import com.sconnect.server.report.context.chart.LatestChartData;
import com.sconnect.server.report.renderer.chart.ScBarChart;
import com.sconnect.server.report.renderer.chart.ScDoughnutChart;
import com.sconnect.server.report.renderer.chart.ScLatestChart;
import com.sconnect.server.report.renderer.chart.ScPieChart;

import java.awt.Graphics2D;
import java.util.Map;

import static com.sconnect.server.common.data.report.configuration.chart.ReportComponentSubType.DOUGHNUT_CHART;
import static com.sconnect.server.common.data.report.configuration.chart.ReportComponentSubType.HORIZONTAL_DOUGHNUT_CHART;
import static com.sconnect.server.common.data.report.configuration.chart.ReportComponentSubType.LATEST_BAR_CHART;
import static com.sconnect.server.common.data.report.configuration.chart.ReportComponentSubType.PIE_CHART;

@Component
public class LatestChartRenderer extends ChartRenderer<LatestChartComponent> {

    @Override
    protected JFreeChart createChart(Graphics2D g2, LatestChartComponent component, ComponentData reportDataSource) {
        ScLatestChart<?,?> latestChart = createLatestChart(component, reportDataSource.getLatestChartData(), reportDataSource.getVariables());
        return latestChart.createChart(g2);
    }

    private ScLatestChart<?,?> createLatestChart(LatestChartComponent component, LatestChartData latestChartData, Map<String, Object> variables) {
        if (LATEST_BAR_CHART == component.getSubType()) {
            ReportBarChartSettings reportBarChartSettings = new ReportBarChartSettings((ReportBarChartSettings) component.getLatestChartSettings());
            return new ScBarChart(reportBarChartSettings, latestChartData, variables);
        } else if (PIE_CHART == component.getSubType()) {
            ReportPieChartSettings reportPieChartSettings = new ReportPieChartSettings((ReportPieChartSettings) component.getLatestChartSettings());
            return new ScPieChart(reportPieChartSettings, latestChartData, variables);
        } else if (DOUGHNUT_CHART == component.getSubType() || HORIZONTAL_DOUGHNUT_CHART == component.getSubType()) {
            ReportDoughnutChartSettings reportDoughnutChartSettings = new ReportDoughnutChartSettings((ReportDoughnutChartSettings) component.getLatestChartSettings());
            return new ScDoughnutChart(reportDoughnutChartSettings, latestChartData, variables);
        } else {
            throw new IllegalArgumentException("Latest chart with subType '" + component.getSubType() + "' is not supported");
        }
    }

    @Override
    public ReportComponentType getType() {
        return ReportComponentType.LATEST_CHART;
    }
}
