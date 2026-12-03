// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.DashboardId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.dashboardreport.DashboardReportConfig;
import com.sconnect.server.common.data.dashboardreport.DashboardReportData;

import java.util.function.Consumer;

public interface DashboardReportService {

    void generateDashboardReport(String baseUrl, DashboardId dashboardId, TenantId tenantId, UserId userId, String reportName,
                                 JsonNode reportParams, String accessToken, long accessTokenExpiration,
                                 Consumer<DashboardReportData> onSuccess, Consumer<Throwable> onFailure);

    void generateReport(TenantId tenantId, DashboardReportConfig reportConfig,
                        String reportsServerEndpointUrl,
                        Consumer<DashboardReportData> onSuccess,
                        Consumer<Throwable> onFailure) throws SconnectException;

}
