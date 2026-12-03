// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.report;

import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.report.ReportTemplateInfo;
import com.sconnect.server.common.data.report.ReportTemplateQuery;
import com.sconnect.server.common.data.report.ReportTemplateType;
import com.sconnect.server.dao.Dao;

import java.util.List;
import java.util.UUID;

public interface ReportTemplateInfoDao extends Dao<ReportTemplateInfo> {

    PageData<ReportTemplateInfo> findReportTemplates(UUID tenantId, ReportTemplateQuery query);

    PageData<ReportTemplateInfo> findCustomerReportTemplates(UUID tenantId, UUID customerId, ReportTemplateQuery query);

    List<ReportTemplateInfo> findReportTemplatesByIds(UUID tenantId, List<UUID> reportTemplateIds);

}
