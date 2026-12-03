// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.report;

import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.ReportId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.report.Report;
import com.sconnect.server.common.data.report.ReportData;
import com.sconnect.server.common.data.report.ReportInfo;
import com.sconnect.server.common.data.report.ReportInfoQuery;
import com.sconnect.server.dao.Dao;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ReportDao extends Dao<Report> {

    void saveData(TenantId tenantId, ReportId reportId, byte[] data);

    ReportData getReportDataById(TenantId tenantId, ReportId reportId);

    PageData<Report> findReports(TenantId tenantId, CustomerId customerId, boolean includeCustomers, PageLink pageLink);

    PageData<ReportInfo> findReportInfos(TenantId tenantId, CustomerId customerId, ReportInfoQuery query);

    List<ReportInfo> findReportByIds(TenantId tenantId, List<UUID> toUUIDs);

    ReportData getReportDataByPublicKey(String publicKey);

    void deleteByTenantId(TenantId tenantId);

    void deleteByTenantIdAndCustomerId(TenantId tenantId, CustomerId customerId);

    Map<String, Long> countReportsByType();

}
