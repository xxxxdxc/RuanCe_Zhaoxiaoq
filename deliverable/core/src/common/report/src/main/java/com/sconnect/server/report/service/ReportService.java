// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.service;

import com.sconnect.server.common.data.job.task.ReportTask;
import com.sconnect.server.common.data.report.ReportData;
import com.sconnect.server.common.data.report.ScReportFormat;
import com.sconnect.server.report.context.ScReportCtx;

public interface ReportService {

    ReportData generateReport(ReportTask task, ScReportCtx ctx) throws Exception;

    ScReportFormat getFormat();

}
