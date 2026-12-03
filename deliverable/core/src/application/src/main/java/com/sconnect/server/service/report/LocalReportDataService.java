// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.report;

import com.google.common.util.concurrent.ListenableFuture;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.ReportTemplateId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.Aggregation;
import com.sconnect.server.common.data.kv.BaseReadTsKvQuery;
import com.sconnect.server.common.data.kv.ReadTsKvQueryResult;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.SortOrder;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.query.AlarmCountQuery;
import com.sconnect.server.common.data.query.AlarmData;
import com.sconnect.server.common.data.query.AlarmDataQuery;
import com.sconnect.server.common.data.query.EntityCountQuery;
import com.sconnect.server.common.data.query.EntityData;
import com.sconnect.server.common.data.query.EntityDataQuery;
import com.sconnect.server.common.data.report.Report;
import com.sconnect.server.common.data.report.ReportTemplate;
import com.sconnect.server.common.data.report.configuration.timewindow.Interval;
import com.sconnect.server.dao.alarm.AlarmService;
import com.sconnect.server.dao.report.ReportService;
import com.sconnect.server.dao.report.ReportTemplateService;
import com.sconnect.server.dao.resource.ImageService;
import com.sconnect.server.exception.AccessDeniedException;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.report.context.ScReportCtx;
import com.sconnect.server.report.datasource.ReportDataService;
import com.sconnect.server.service.query.EntityQueryService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.permission.AccessControlService;
import com.sconnect.server.service.telemetry.ScTelemetryService;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;

import static com.sconnect.server.common.data.report.configuration.timewindow.TimeIntervalCalculator.getIntervalTs;
import static com.sconnect.server.common.data.report.configuration.timewindow.TimeIntervalCalculator.getIntervalType;

@RequiredArgsConstructor
@ScCoreComponent
@Service
public class LocalReportDataService implements ReportDataService {

    private final EntityQueryService entityQueryService;
    private final AlarmService alarmService;
    private final ScTelemetryService scTelemetryService;
    private final AccessControlService accessControlService;
    private final ReportTemplateService reportTemplateService;
    private final ImageService imageService;
    private final ReportService reportService;

    @Override
    public ReportTemplate findReportTemplate(ReportTemplateId templateId, ScReportCtx ctx) throws SconnectException {
        SecurityUser securityUser = getSecurityUser(ctx);
        ReportTemplate reportTemplate = checkNotNull(reportTemplateService.findReportTemplateById(securityUser.getTenantId(), templateId));
        accessControlService.checkPermission(securityUser, Resource.REPORT_TEMPLATE, Operation.READ, templateId, reportTemplate);
        return reportTemplate;
    }

    @Override
    public byte[] downloadImage(String type, String key, ScReportCtx ctx) throws SconnectException {
        SecurityUser securityUser = getSecurityUser(ctx);
        TenantId tenantId = "system".equals(type) ? TenantId.SYS_TENANT_ID : securityUser.getTenantId();
        ScResourceInfo imageInfo = checkNotNull(imageService.getImageInfoByTenantIdAndKey(tenantId, key));
        return checkNotNull(imageService.getImageData(tenantId, imageInfo.getId()));
    }

    @Override
    public byte[] downloadPublicImage(String publicKey, ScReportCtx ctx) throws SconnectException {
        SecurityUser securityUser = getSecurityUser(ctx);
        ScResourceInfo imageInfo = checkNotNull(imageService.getPublicImageInfoByKey(publicKey));
        return checkNotNull(imageService.getImageData(securityUser.getTenantId(), imageInfo.getId()));
    }

    @Override
    public PageData<EntityData> findEntityDataByQuery(EntityDataQuery query, ScReportCtx ctx) {
        return entityQueryService.findEntityDataByQuery(getSecurityUser(ctx), query);
    }

    @Override
    public Long countEntitiesByQuery(EntityCountQuery query, ScReportCtx ctx) {
        return entityQueryService.countEntitiesByQuery(getSecurityUser(ctx), query);
    }

    @Override
    public PageData<AlarmData> findAlarmDataByQuery(AlarmDataQuery query, ScReportCtx ctx) {
        return entityQueryService.findAlarmDataByQuery(getSecurityUser(ctx), query);
    }

    @Override
    public PageData<AlarmData> findAlarmDataByQueryForEntities(AlarmDataQuery query, Collection<EntityId> entityIds, ScReportCtx ctx) {
        SecurityUser securityUser = getSecurityUser(ctx);
        return alarmService.findAlarmDataByQueryForEntities(securityUser.getTenantId(), securityUser.getUserPermissions(), query, entityIds);
    }

    @Override
    public Long countAlarmsByQuery(AlarmCountQuery query, ScReportCtx ctx) {
        return entityQueryService.countAlarmsByQuery(getSecurityUser(ctx), query);
    }

    @SneakyThrows
    @Override
    public List<TsKvEntry> getTimeseries(EntityId entityId, List<String> keys, Long startTs, Long endTs, Interval interval, String timeZone, Aggregation agg, SortOrder.Direction sortOrder,
                                         Integer limit, boolean useStrictDataTypes, ScReportCtx ctx) {
        return getOrEmptyIfAccessDenied(scTelemetryService.getTimeseries(entityId, keys, startTs, endTs, getIntervalType(interval), getIntervalTs(interval), timeZone, limit, agg, sortOrder.name(), useStrictDataTypes, getSecurityUser(ctx))); // .get() will be interrupted on task processing timeout
    }

    @SneakyThrows
    @Override
    public List<ReadTsKvQueryResult> findTimeseriesByQueries(EntityId entityId, List<BaseReadTsKvQuery> queries, ScReportCtx ctx) {
        return getOrEmptyIfAccessDenied(scTelemetryService.getTimeseriesByReadQueries(entityId, queries, getSecurityUser(ctx)));
    }

    @Override
    public Report createReport(Report report, byte[] data, ScReportCtx ctx) throws SconnectException {
        accessControlService.checkPermission(getSecurityUser(ctx), Resource.REPORT, Operation.CREATE);
        return reportService.createReport(report, data);
    }

    private <T> List<T> getOrEmptyIfAccessDenied(ListenableFuture<List<T>> future) throws InterruptedException, ExecutionException {
        try {
            return future.get();
        } catch (ExecutionException e) {
            if (e.getCause() instanceof AccessDeniedException) {
                return Collections.emptyList();
            }
            throw e;
        }
    }

    private SecurityUser getSecurityUser(ScReportCtx ctx) {
        return ((LocalScReportCtxProvider.LocalScReportCtx) ctx).getSecurityUser();
    }

    private <T> T checkNotNull(T reference) throws SconnectException {
        if (reference == null) {
            throw new SconnectException("Requested item wasn't found!", SconnectErrorCode.ITEM_NOT_FOUND);
        }
        return reference;
    }
}
