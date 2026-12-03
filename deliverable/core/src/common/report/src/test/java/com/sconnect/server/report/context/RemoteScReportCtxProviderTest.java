// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.context;

import org.junit.jupiter.api.Test;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.task.ReportTask;
import com.sconnect.server.common.data.report.configuration.CsvReportTemplateConfig;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Covers the wiring between {@link ReportTask#isNonProduction()} and {@link ScReportCtx#isNonProduction()}:
 * the realistic regression is a future {@code newContext}/{@code createSubReportCxt} builder call site that
 * forgets to copy the flag and silently defaults to {@code false}.
 */
public class RemoteScReportCtxProviderTest {

    @Test
    void testNewContextAndSubReportCtxTrackNonProductionTrue() {
        ScReportCtx ctx = newContext(true);

        assertThat(ctx.isNonProduction()).isTrue();
        assertThat(ctx.createSubReportCxt(ctx.getConfiguration()).isNonProduction()).isTrue();
    }

    @Test
    void testNewContextTracksNonProductionFalse() {
        ScReportCtx ctx = newContext(false);

        assertThat(ctx.isNonProduction()).isFalse();
        assertThat(ctx.createSubReportCxt(ctx.getConfiguration()).isNonProduction()).isFalse();
    }

    private ScReportCtx newContext(boolean nonProduction) {
        RemoteScReportCtxProvider provider = new RemoteScReportCtxProvider(mock(ScExpressionInvokeService.class));

        ReportTask task = ReportTask.builder()
                .tenantId(TenantId.fromUUID(UUID.randomUUID()))
                .reportTemplateConfig(CsvReportTemplateConfig.builder().timeDataPattern("yyyy-MM-dd").build())
                .accessToken("token")
                .nonProduction(nonProduction)
                .build();

        return provider.newContext(task);
    }

}
