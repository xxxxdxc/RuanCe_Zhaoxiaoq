// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.report;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.common.data.job.task.ReportTask;
import com.sconnect.server.common.data.report.configuration.ReportTemplateConfig;
import com.sconnect.server.report.context.ScReportCtx;
import com.sconnect.server.report.context.ScReportCtxProvider;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.model.token.JwtTokenFactory;

import static com.sconnect.server.report.util.ReportUtils.formatTimestamp;

@RequiredArgsConstructor
@Primary
@Service
public class LocalScReportCtxProvider implements ScReportCtxProvider {

    private final JwtTokenFactory tokenFactory;
    private final ScExpressionInvokeService scExpressionInvokeService;

    @Override
    public LocalScReportCtx newContext(ReportTask task) {
        SecurityUser securityUser = tokenFactory.parseAccessJwtToken(task.getAccessToken());
        return LocalScReportCtx.builder()
                .tenantId(securityUser.getTenantId())
                .scExpressionInvokeService(scExpressionInvokeService)
                .configuration(task.getReportTemplateConfig())
                .userId(task.getUserId())
                .userOwnerId(task.getUserOwnerId())
                .timeZone(task.getTimezone())
                .accessToken(task.getAccessToken())
                .accessTokenExpTs(task.getAccessTokenExpirationTs())
                .securityUser(securityUser)
                .reportCreatedTime(formatTimestamp(System.currentTimeMillis(), task.getReportTemplateConfig().getTimeDataPattern(), task.getTimezone()))
                .nonProduction(task.isNonProduction())
                .build();
    }

    @Data
    @SuperBuilder(toBuilder = true)
    public static class LocalScReportCtx extends ScReportCtx {

        private final SecurityUser securityUser;

        @Override
        public ScReportCtx createSubReportCxt(ReportTemplateConfig reportTemplateConfig) {
            LocalScReportCtx copy = this.toBuilder().configuration(reportTemplateConfig).build();

            copy.getParams().putAll(this.getParams());

            return copy;
        }
    }

}
