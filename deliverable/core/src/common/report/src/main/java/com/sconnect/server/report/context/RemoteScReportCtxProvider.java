// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.context;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import com.sconnect.rest.client.RestClient;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.common.data.job.task.ReportTask;
import com.sconnect.server.common.data.report.configuration.ReportTemplateConfig;

import java.io.IOException;

import static com.sconnect.server.report.util.ReportUtils.formatTimestamp;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@RequiredArgsConstructor
@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.REPORT + "'")
@Service
public class RemoteScReportCtxProvider implements ScReportCtxProvider {

    @Value("${service.sc_core.base_url:http://localhost:${server.port}}")
    private String scCoreBaseUrl;

    private final ScExpressionInvokeService scExpressionInvokeService;

    @Override
    public ScReportCtx newContext(ReportTask task) {
        return RemoteScReportCtx.builder()
                .tenantId(task.getTenantId())
                .scExpressionInvokeService(scExpressionInvokeService)
                .configuration(task.getReportTemplateConfig())
                .userId(task.getUserId())
                .userOwnerId(task.getUserOwnerId())
                .timeZone(task.getTimezone())
                .accessToken(task.getAccessToken())
                .accessTokenExpTs(task.getAccessTokenExpirationTs())
                .restClient(new RestClient(new RestTemplate(), scCoreBaseUrl, RestClient.AuthType.JWT, task.getAccessToken()))
                .reportCreatedTime(formatTimestamp(System.currentTimeMillis(), task.getReportTemplateConfig().getTimeDataPattern(), task.getTimezone()))
                .nonProduction(task.isNonProduction())
                .build();
    }

    @Data
    @SuperBuilder(toBuilder = true)
    public static class RemoteScReportCtx extends ScReportCtx {

        private final RestClient restClient;

        @Override
        public void close() throws IOException {
            super.close();
            restClient.close();
        }

        @Override
        public ScReportCtx createSubReportCxt(ReportTemplateConfig reportTemplateConfig) {
            RemoteScReportCtx copy = this.toBuilder().configuration(reportTemplateConfig).build();

            copy.getParams().putAll(this.getParams());

            return copy;
        }

    }

}
