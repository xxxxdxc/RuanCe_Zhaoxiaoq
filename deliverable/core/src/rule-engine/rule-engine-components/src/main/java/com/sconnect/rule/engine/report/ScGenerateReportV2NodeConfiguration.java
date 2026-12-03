// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.report;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.report.ReportConfig;

@Data
public class ScGenerateReportV2NodeConfiguration implements NodeConfiguration<ScGenerateReportV2NodeConfiguration> {

    private boolean useConfigFromMessage;
    private ReportConfig config;

    @Override
    public ScGenerateReportV2NodeConfiguration defaultConfiguration() {
        return new ScGenerateReportV2NodeConfiguration();
    }

}
