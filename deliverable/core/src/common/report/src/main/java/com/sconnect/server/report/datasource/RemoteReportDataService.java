// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.datasource;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rest.client.RestClient;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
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
import com.sconnect.server.report.context.RemoteScReportCtxProvider;
import com.sconnect.server.report.context.ScReportCtx;

import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static com.sconnect.server.common.data.report.configuration.timewindow.TimeIntervalCalculator.getIntervalTs;
import static com.sconnect.server.common.data.report.configuration.timewindow.TimeIntervalCalculator.getIntervalType;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.REPORT + "'")
@Service
public class RemoteReportDataService implements ReportDataService {

    @Override
    public ReportTemplate findReportTemplate(ReportTemplateId templateId, ScReportCtx ctx) {
        try {
            return getRestClient(ctx).findReportTemplate(templateId);
        } catch (RestClientResponseException e) {
            throw handleRestClientException(e);
        }
    }

    @Override
    public byte[] downloadImage(String type, String key, ScReportCtx ctx) throws SconnectException {
        RestClient restClient = getRestClient(ctx);
        try {
            return restClient.downloadImage(type, key);
        } catch (IOException e) {
            throw new SconnectException("Failed to download image", e, SconnectErrorCode.GENERAL);
        } catch (RestClientResponseException e) {
            throw handleRestClientException(e);
        }
    }

    @Override
    public byte[] downloadPublicImage(String publicKey, ScReportCtx ctx) throws SconnectException {
        RestClient restClient = getRestClient(ctx);
        try {
            return restClient.downloadPublicImage(publicKey);
        } catch (IOException e) {
            throw new SconnectException("Failed to download public image", e, SconnectErrorCode.GENERAL);
        } catch (RestClientResponseException e) {
            throw handleRestClientException(e);
        }
    }

    @Override
    public PageData<EntityData> findEntityDataByQuery(EntityDataQuery query, ScReportCtx ctx) {
        try {
            return getRestClient(ctx).findEntityDataByQuery(query);
        } catch (RestClientResponseException e) {
            throw handleRestClientException(e);
        }
    }

    @Override
    public Long countEntitiesByQuery(EntityCountQuery query, ScReportCtx ctx) {
        try {
            return getRestClient(ctx).countEntitiesByQuery(query);
        } catch (RestClientResponseException e) {
            throw handleRestClientException(e);
        }
    }

    @Override
    public PageData<AlarmData> findAlarmDataByQuery(AlarmDataQuery query, ScReportCtx ctx) {
        try {
            return getRestClient(ctx).findAlarmDataByQuery(query);
        } catch (RestClientResponseException e) {
            throw handleRestClientException(e);
        }
    }

    @Override
    public PageData<AlarmData> findAlarmDataByQueryForEntities(AlarmDataQuery query, Collection<EntityId> entityIds, ScReportCtx ctx) {
        try {
            return getRestClient(ctx).findAlarmDataByQuery(query);
        } catch (RestClientResponseException e) {
            throw handleRestClientException(e);
        }
    }

    @Override
    public Long countAlarmsByQuery(AlarmCountQuery query, ScReportCtx ctx) {
        try {
            return getRestClient(ctx).countAlarmsByQuery(query);
        } catch (RestClientResponseException e) {
            throw handleRestClientException(e);
        }
    }

    @Override
    public List<TsKvEntry> getTimeseries(EntityId entityId, List<String> keys, Long startTs, Long endTs, Interval interval, String timeZone, Aggregation agg, SortOrder.Direction sortOrder,
                                         Integer limit, boolean useStrictDataTypes, ScReportCtx ctx) {
        try {
            return getRestClient(ctx).getTimeseries(entityId, keys, getIntervalTs(interval), getIntervalType(interval), timeZone, agg, sortOrder, startTs, endTs, limit, useStrictDataTypes);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == HttpStatus.FORBIDDEN.value()) {
                return Collections.emptyList();
            }
            throw handleRestClientException(e);
        }
    }

    @Override
    public List<ReadTsKvQueryResult> findTimeseriesByQueries(EntityId entityId, List<BaseReadTsKvQuery> queries, ScReportCtx ctx) {
        try {
            return getRestClient(ctx).getTimeseriesByQueries(entityId, queries);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == HttpStatus.FORBIDDEN.value()) {
                return Collections.emptyList();
            }
            throw handleRestClientException(e);
        }
    }

    @Override
    public Report createReport(Report report, byte[] data, ScReportCtx ctx) {
        try {
            return getRestClient(ctx).createReport(report, data);
        } catch (RestClientResponseException e) {
            throw handleRestClientException(e);
        }
    }

    private RuntimeException handleRestClientException(RestClientResponseException e) {
        return new RuntimeException(extractErrorMessage(e.getResponseBodyAsString()), e);
    }

    private String extractErrorMessage(String responseBody) {
        try {
            JsonNode root = JacksonUtil.toJsonNode(responseBody);
            if (root != null && root.hasNonNull("message")) {
                return root.path("message").asText(responseBody);
            }
            return responseBody;
        } catch (Exception e) {
            return responseBody;
        }
    }

    private RestClient getRestClient(ScReportCtx ctx) {
        return ((RemoteScReportCtxProvider.RemoteScReportCtx) ctx).getRestClient();
    }

}
