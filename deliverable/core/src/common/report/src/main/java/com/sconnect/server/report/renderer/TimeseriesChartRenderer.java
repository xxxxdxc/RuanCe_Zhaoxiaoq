// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer;

import org.jfree.chart.JFreeChart;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.report.configuration.chart.ReportBarChartWithLabelsSettings;
import com.sconnect.server.common.data.report.configuration.chart.ReportRangeChartSettings;
import com.sconnect.server.common.data.report.configuration.chart.ReportTimeSeriesChartSettings;
import com.sconnect.server.common.data.report.configuration.chart.TimeSeriesChartKeySettings;
import com.sconnect.server.common.data.report.configuration.components.ReportComponentType;
import com.sconnect.server.common.data.report.configuration.components.TimeseriesChartComponent;
import com.sconnect.server.report.context.ComponentData;
import com.sconnect.server.report.context.chart.TsChartData;
import com.sconnect.server.report.renderer.chart.ScTimeSeriesChart;
import com.sconnect.server.report.renderer.chart.ScVisualMap;

import java.awt.Graphics2D;

@Component
public class TimeseriesChartRenderer extends ChartRenderer<TimeseriesChartComponent> {

    @Override
    protected JFreeChart createChart(Graphics2D g2, TimeseriesChartComponent component, ComponentData reportDataSource) {

        ReportTimeSeriesChartSettings chartSettings;
        ReportTimeSeriesChartSettings inputSettings = component.getTimeSeriesChartSettings();
        ScVisualMap visualMap = null;
        String units = null;
        Integer decimals = null;
        if (inputSettings instanceof ReportBarChartWithLabelsSettings inputBarChartWithLabelsSettings) {
            ReportBarChartWithLabelsSettings barChartWithLabelsSettings = new ReportBarChartWithLabelsSettings(inputBarChartWithLabelsSettings);

            TimeSeriesChartKeySettings keySettings = barChartWithLabelsSettings.toTimeSeriesChartKeySettings();

            TsChartData data = reportDataSource.getTsChartData();
            data.getChartData().forEach(chartData -> chartData.getDataKeys().forEach(chartDataKey -> {
                chartDataKey.setSettings(keySettings);
                chartDataKey.setDecimals(barChartWithLabelsSettings.getBarDecimals());
                chartDataKey.setUnits("");
            }));

            units = barChartWithLabelsSettings.getBarUnits();
            decimals = barChartWithLabelsSettings.getBarDecimals();
            chartSettings = barChartWithLabelsSettings;
        } else if (inputSettings instanceof ReportRangeChartSettings inputRangeChartSettings) {
            ReportRangeChartSettings reportRangeChartSettings = new ReportRangeChartSettings(inputRangeChartSettings);
            TimeSeriesChartKeySettings keySettings = reportRangeChartSettings.toTimeSeriesChartKeySettings();
            TsChartData data = reportDataSource.getTsChartData();
            data.getChartData().forEach(chartData -> chartData.getDataKeys().forEach(chartDataKey -> {
                chartDataKey.setSettings(keySettings);
                chartDataKey.setDecimals(reportRangeChartSettings.getRangeDecimals());
                chartDataKey.setUnits(reportRangeChartSettings.getRangeUnits());
            }));

            visualMap = new ScVisualMap(reportRangeChartSettings.getOutOfRangeColor(), reportDataSource.getTsChartData().getRangeItems(),
                    reportRangeChartSettings.getFillArea(), reportRangeChartSettings.getFillAreaOpacity());

            units = reportRangeChartSettings.getRangeUnits();
            decimals = reportRangeChartSettings.getRangeDecimals();
            reportRangeChartSettings.getYAxes().get("default").setUnits(units);
            reportRangeChartSettings.getYAxes().get("default").setDecimals(decimals);
            chartSettings = reportRangeChartSettings;
        } else {
            chartSettings = new ReportTimeSeriesChartSettings(inputSettings);
        }

        ScTimeSeriesChart timeSeriesChart = new ScTimeSeriesChart(chartSettings, reportDataSource.getTsChartData(), reportDataSource.getVariables(),
                                                                  visualMap, units, decimals);

        return timeSeriesChart.createChart(g2);
    }

    @Override
    public ReportComponentType getType() {
        return ReportComponentType.TIME_SERIES_CHART;
    }

}
