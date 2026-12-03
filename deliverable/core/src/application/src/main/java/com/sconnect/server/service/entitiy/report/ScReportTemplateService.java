// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.report;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.report.ReportTemplate;

public interface ScReportTemplateService {

    ReportTemplate save(ReportTemplate reportTemplate, User user) throws Exception;

    void delete(ReportTemplate reportTemplate, User user);

}
