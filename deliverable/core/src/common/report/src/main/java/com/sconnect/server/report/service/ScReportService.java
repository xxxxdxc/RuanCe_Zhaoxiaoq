// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.job.task.ReportTask;
import com.sconnect.server.common.data.report.Report;
import com.sconnect.server.common.data.report.ReportData;
import com.sconnect.server.common.data.report.ScReportFormat;
import com.sconnect.server.common.data.report.configuration.ReportTemplateConfig;
import com.sconnect.server.report.context.ScReportCtx;
import com.sconnect.server.report.context.ScReportCtxProvider;
import com.sconnect.server.report.datasource.ReportDataService;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@Service
public class ScReportService {
    private final Map<ScReportFormat, ReportService> reportServices = new EnumMap<>(ScReportFormat.class);
    private final ScReportCtxProvider contextProvider;
    private final ReportDataService dataService;
    private ExecutorService executor;

    @Value("${reports.test_report_pool_size:12}")
    private int testReportThreads;

    @PostConstruct
    private void init() {
        executor = Executors.newFixedThreadPool(testReportThreads, SconnectThreadFactory.forName(getClass().getSimpleName()));
    }

    @PreDestroy
    public void shutdownExecutor() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    private ScReportService(List<ReportService> reportServices, @Lazy ScReportCtxProvider contextProvider, @Lazy ReportDataService dataService) {
        reportServices.forEach(service -> {
            ScReportFormat format = service.getFormat();
            if (format != null) {
                this.reportServices.put(format, service);
            }
        });
        this.contextProvider = contextProvider;
        this.dataService = dataService;
    }

    public Future<ReportData> generateTestReport(ReportTask task) {
        return executor.submit(() -> {
            try (ScReportCtx ctx = contextProvider.newContext(task)) {
                return generateReport(task, ctx);
            }
        });
    }

    public Report generateReport(ReportTask task) throws Exception {
        try (ScReportCtx ctx = contextProvider.newContext(task)) {
            ReportData reportData = generateReport(task, ctx);

            Report report = new Report();
            report.setTenantId(task.getTenantId());
            report.setCustomerId(task.getCustomerId());
            report.setTemplateId(task.getReportTemplateId());
            report.setFormat(task.getReportTemplateConfig().getFormat());
            report.setName(reportData.getName());
            report.setUserId(task.getUserId());
            report.setPublic(task.isMakePublic());
            return dataService.createReport(report, reportData.getData(), ctx);
        }
    }

    private ReportData generateReport(ReportTask task, ScReportCtx ctx) throws Exception {
        ReportTemplateConfig configuration = task.getReportTemplateConfig();
        return reportServices.get(configuration.getFormat()).generateReport(task, ctx);
    }

}
