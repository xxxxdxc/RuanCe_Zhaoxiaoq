// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.consumer;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.common.data.job.task.ReportTask;
import com.sconnect.server.common.data.job.task.ReportTaskResult;
import com.sconnect.server.common.data.report.Report;
import com.sconnect.server.queue.task.TaskProcessor;
import com.sconnect.server.queue.util.ScReportComponent;
import com.sconnect.server.report.service.ScReportService;

@ScReportComponent
@Component
@RequiredArgsConstructor
public class ReportTaskProcessor extends TaskProcessor<ReportTask, ReportTaskResult> {

    private final ScReportService scReportService;

    @Value("${reports.generation_timeout_ms:120000}")
    private int timeoutMs;

    @Override
    public ReportTaskResult process(ReportTask task) throws Exception {
        Report report = scReportService.generateReport(task);
        return ReportTaskResult.success(task, report);
    }

    @Override
    public long getProcessingTimeout(ReportTask task) {
        return timeoutMs;
    }

    @Override
    public JobType getJobType() {
        return JobType.REPORT;
    }

}
