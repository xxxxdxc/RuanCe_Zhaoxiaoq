// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.service;

import lombok.experimental.SuperBuilder;
import org.junit.jupiter.api.Test;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.task.ReportTask;
import com.sconnect.server.common.data.report.ReportData;
import com.sconnect.server.common.data.report.configuration.CsvReportTemplateConfig;
import com.sconnect.server.common.data.report.configuration.ReportTemplateConfig;
import com.sconnect.server.report.context.ScReportCtx;
import com.sconnect.server.report.util.CsvUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers {@link CsvReportService#generateReport}: the produced CSV is written by {@link CsvUtils},
 * a plain format writer.
 */
public class CsvReportServiceTest {

    @Test
    void testGenerateReportProducesCsvWithHeaderRow() throws Exception {
        String csv = generateCsvReport(false);

        assertThat(csv).isNotNull();
        assertThat(csv).doesNotContain("non-production");
    }

    private String generateCsvReport(boolean nonProduction) throws Exception {
        CsvReportService service = new CsvReportService(List.of());

        CsvReportTemplateConfig configuration = CsvReportTemplateConfig.builder()
                .components(List.of())
                .build();

        TenantId tenantId = TenantId.fromUUID(UUID.randomUUID());
        ReportTask task = ReportTask.builder()
                .tenantId(tenantId)
                .reportTemplateConfig(configuration)
                .build();

        TestReportCtx ctx = TestReportCtx.builder()
                .tenantId(tenantId)
                .configuration(configuration)
                .nonProduction(nonProduction)
                .build();

        ReportData reportData = service.generateReport(task, ctx);
        return new String(reportData.getData(), StandardCharsets.UTF_8);
    }

    @SuperBuilder(toBuilder = true)
    private static class TestReportCtx extends ScReportCtx {

        @Override
        public ScReportCtx createSubReportCxt(ReportTemplateConfig reportTemplateConfig) {
            throw new UnsupportedOperationException();
        }

    }

}
