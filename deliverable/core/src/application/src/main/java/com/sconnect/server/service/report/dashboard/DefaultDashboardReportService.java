// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.report.dashboard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.cache.limits.RateLimitService;
import com.sconnect.server.common.data.dashboardreport.DashboardReportConfig;
import com.sconnect.server.common.data.dashboardreport.DashboardReportData;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.DashboardId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.limit.LimitedApi;
import com.sconnect.rule.engine.api.DashboardReportService;
import com.sconnect.server.report.util.WebReportClient;
import com.sconnect.server.service.security.model.token.AccessJwtToken;
import com.sconnect.server.service.security.system.SystemSecurityService;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Requests dashboard reports from the report service and passes the produced artifacts to the caller.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DefaultDashboardReportService implements DashboardReportService {

    @Value("${reports.rate_limits.enabled:false}")
    private boolean rateLimitsEnabled;

    @Value("${reports.rate_limits.configuration:5:300}")
    private String rateLimitsConfiguration;

    private final WebReportClient webReportClient;
    private final SystemSecurityService systemSecurityService;
    private final RateLimitService rateLimitService;

    private void checkLimits(TenantId tenantId) {
        if (rateLimitsEnabled) {
            if (!rateLimitService.checkRateLimit(LimitedApi.REPORTS, (Object) tenantId, rateLimitsConfiguration)) {
                log.trace("[{}] Report generation limits exceeded!", tenantId);
                throw new RuntimeException("Failed to generate report due to rate limits!");
            }
        }
    }

    @Override
    public void generateDashboardReport(String baseUrl, DashboardId dashboardId, TenantId tenantId, UserId userId, String reportName,
                                        JsonNode reportParams, String accessToken, long accessTokenExpiration,
                                        Consumer<DashboardReportData> onSuccess, Consumer<Throwable> onFailure) {
        checkLimits(tenantId);
        log.trace("[{}] Executing generateDashboardReport, baseUrl [{}], dashboardId [{}], userId [{}]", tenantId, baseUrl, dashboardId, userId);

        ObjectNode dashboardReportRequest = JacksonUtil.newObjectNode();
        dashboardReportRequest.put("baseUrl", baseUrl);
        dashboardReportRequest.put("dashboardId", dashboardId.toString());
        dashboardReportRequest.set("reportParams", reportParams);
        dashboardReportRequest.put("name", reportName);
        dashboardReportRequest.put("token", accessToken);
        dashboardReportRequest.put("expiration", accessTokenExpiration);
        webReportClient.requestDashboardReport(dashboardReportRequest, null, onSuccess, onFailure);
    }

    @Override
    public void generateReport(TenantId tenantId, DashboardReportConfig reportConfig, String reportsServerEndpointUrl, Consumer<DashboardReportData> onSuccess, Consumer<Throwable> onFailure) throws SconnectException {
        checkLimits(tenantId);
        log.trace("[{}] Executing generateReport, reportConfig [{}]", tenantId, reportConfig);
        AccessJwtToken accessToken = systemSecurityService.createUserAccessToken(tenantId, new UserId(UUID.fromString(reportConfig.getUserId())));
        webReportClient.requestDashboardReport(reportConfig, reportsServerEndpointUrl, accessToken.getToken(),
                accessToken.getClaims().getExpiration().getTime(), onSuccess, onFailure);
    }

}
