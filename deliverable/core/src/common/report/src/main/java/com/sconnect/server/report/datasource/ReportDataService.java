// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.datasource;

import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.ReportTemplateId;
import com.sconnect.server.common.data.kv.Aggregation;
import com.sconnect.server.common.data.kv.BaseReadTsKvQuery;
import com.sconnect.server.common.data.kv.ReadTsKvQueryResult;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.SortOrder;
import com.sconnect.server.common.data.query.AlarmCountQuery;
import com.sconnect.server.common.data.query.AlarmData;
import com.sconnect.server.common.data.query.AlarmDataQuery;
import com.sconnect.server.common.data.query.EntityCountQuery;
import com.sconnect.server.common.data.query.EntityData;
import com.sconnect.server.common.data.query.EntityDataQuery;
import com.sconnect.server.common.data.report.Report;
import com.sconnect.server.common.data.report.ReportTemplate;
import com.sconnect.server.common.data.report.configuration.timewindow.Interval;
import com.sconnect.server.report.context.ScReportCtx;

import java.util.Collection;
import java.util.List;

public interface ReportDataService {

    ReportTemplate findReportTemplate(ReportTemplateId templateId, ScReportCtx ctx) throws SconnectException;

    byte[] downloadImage(String type, String key, ScReportCtx ctx) throws SconnectException;

    byte[] downloadPublicImage(String publicKey, ScReportCtx ctx) throws SconnectException;

    PageData<EntityData> findEntityDataByQuery(EntityDataQuery query, ScReportCtx ctx);

    Long countEntitiesByQuery(EntityCountQuery query, ScReportCtx ctx);

    PageData<AlarmData> findAlarmDataByQuery(AlarmDataQuery query, ScReportCtx ctx);

    PageData<AlarmData> findAlarmDataByQueryForEntities(AlarmDataQuery query, Collection<EntityId> entityIds, ScReportCtx ctx);

    Long countAlarmsByQuery(AlarmCountQuery query, ScReportCtx ctx);

    List<TsKvEntry> getTimeseries(EntityId entityId, List<String> keys, Long startTs, Long endTs,
                                  Interval interval, String timeZone, Aggregation agg, SortOrder.Direction sortOrder,
                                  Integer limit, boolean useStrictDataTypes, ScReportCtx ctx);

    List<ReadTsKvQueryResult> findTimeseriesByQueries(EntityId entityId, List<BaseReadTsKvQuery> queries, ScReportCtx ctx);

    Report createReport(Report report, byte[] data, ScReportCtx ctx) throws SconnectException;

}
