// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor.report;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.ReportTemplateId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.report.ReportTemplate;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.gen.edge.v1.ReportTemplateUpdateMsg;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

@Slf4j
public abstract class BaseReportTemplateProcessor extends BaseEdgeProcessor {

    @Autowired
    private DataValidator<ReportTemplate> reportTemplateDataValidator;

    protected Boolean saveOrUpdateReportTemplate(TenantId tenantId, ReportTemplateId reportTemplateId, ReportTemplateUpdateMsg reportTemplateUpdateMsg) {
        boolean created = false;
        try {
            ReportTemplate reportTemplate = JacksonUtil.fromString(reportTemplateUpdateMsg.getEntity(), ReportTemplate.class, true);
            if (reportTemplate == null) {
                throw new RuntimeException("[{" + tenantId + "}] reportTemplateUpdateMsg {" + reportTemplateUpdateMsg + "} cannot be converted to report template");
            }
            ReportTemplate reportTemplateById = edgeCtx.getReportTemplateService().findReportTemplateById(tenantId, reportTemplateId);
            if (reportTemplateById == null) {
                created = true;
                reportTemplate.setId(null);
            }
            reportTemplateDataValidator.validate(reportTemplate, ReportTemplate::getTenantId);
            if (created) {
                reportTemplate.setId(reportTemplateId);
            }
            edgeCtx.getReportTemplateService().saveReportTemplate(reportTemplate, false);
        } catch (Exception e) {
            log.error("[{}] Failed to process report template update msg [{}]", tenantId, reportTemplateUpdateMsg, e);
            throw e;
        }
        return created;
    }

    protected void deleteReportTemplate(TenantId tenantId, ReportTemplateId reportTemplateId) {
        ReportTemplate reportTemplateToDelete = edgeCtx.getReportTemplateService().findReportTemplateById(tenantId, reportTemplateId);
        if (reportTemplateToDelete != null) {
            edgeCtx.getReportTemplateService().deleteReportTemplate(tenantId, reportTemplateId);
            pushReportTemplateDeletedEventToRuleEngine(tenantId, reportTemplateToDelete);
        }
    }

    protected void pushReportTemplateDeletedEventToRuleEngine(TenantId tenantId, ReportTemplate reportTemplate) {
        pushReportTemplateEventToRuleEngine(tenantId, reportTemplate, ScMsgType.ENTITY_DELETED);
    }

    protected void pushReportTemplateEventToRuleEngine(TenantId tenantId, ReportTemplate reportTemplate, ScMsgType msgType) {
        pushReportTemplateEventToRuleEngine(tenantId, null, reportTemplate, msgType);
    }

    protected void pushReportTemplateEventToRuleEngine(TenantId tenantId, Edge edge, ReportTemplate reportTemplate, ScMsgType msgType) {
        try {
            CustomerId customerId = reportTemplate.getCustomerId();
            String reportTemplateAsString = JacksonUtil.toString(reportTemplate);
            ScMsgMetaData scMsgMetaData = edge == null ? new ScMsgMetaData() : getEdgeActionScMsgMetaData(edge, customerId);
            pushEntityEventToRuleEngine(tenantId, reportTemplate.getId(), customerId, msgType, reportTemplateAsString, scMsgMetaData);
        } catch (Exception e) {
            log.warn("[{}][{}] Failed to push report template action to rule engine: {}", tenantId, reportTemplate.getId(), msgType.name(), e);
        }
    }
}
