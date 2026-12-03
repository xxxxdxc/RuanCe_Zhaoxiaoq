// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.context;

import com.sconnect.server.common.data.job.task.ReportTask;

public interface ScReportCtxProvider {

    ScReportCtx newContext(ReportTask task);

}
