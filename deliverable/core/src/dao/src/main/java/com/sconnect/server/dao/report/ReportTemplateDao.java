// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.report;

import com.sconnect.server.common.data.id.ReportTemplateId;
import com.sconnect.server.common.data.report.ReportTemplate;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.ExportableCustomerEntityDao;
import com.sconnect.server.dao.TenantEntityDao;

import java.util.Map;

public interface ReportTemplateDao extends Dao<ReportTemplate>, TenantEntityDao<ReportTemplate>, ExportableCustomerEntityDao<ReportTemplate, ReportTemplateId> {

    Map<String, Map<String, Long>> countTemplateByFormatAndType();

}
