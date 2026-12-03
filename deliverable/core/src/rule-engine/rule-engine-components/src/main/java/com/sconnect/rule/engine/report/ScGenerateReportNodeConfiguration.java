// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.report;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.dashboardreport.DashboardReportConfig;

@Data
public class ScGenerateReportNodeConfiguration implements NodeConfiguration<ScGenerateReportNodeConfiguration> {

    private boolean useSystemReportsServer;
    private String reportsServerEndpointUrl;
    private boolean useReportConfigFromMessage;
    private DashboardReportConfig reportConfig;

    @Override
    public ScGenerateReportNodeConfiguration defaultConfiguration() {
        ScGenerateReportNodeConfiguration configuration = new ScGenerateReportNodeConfiguration();
        configuration.setUseSystemReportsServer(true);
        configuration.setUseReportConfigFromMessage(true);
        return configuration;
    }
}
