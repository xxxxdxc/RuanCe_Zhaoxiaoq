// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.report;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.id.ReportTemplateId;
import com.sconnect.server.common.data.report.ReportTemplate;
import com.sconnect.server.dao.report.ReportTemplateService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;

@Service
@ScCoreComponent
@RequiredArgsConstructor
public class DefaultScReportTemplateService extends AbstractScEntityService implements ScReportTemplateService {

    private final ReportTemplateService reportTemplateService;

    @Override
    public ReportTemplate save(ReportTemplate reportTemplate, User user) throws Exception {
        try {
            ReportTemplate savedReportTemplate = checkNotNull(reportTemplateService.saveReportTemplate(reportTemplate));
            autoCommit(user, savedReportTemplate.getId());
            logEntityActionService.logEntityAction(user.getTenantId(), savedReportTemplate.getId(), savedReportTemplate,
                    savedReportTemplate.getCustomerId(),
                    reportTemplate.getId() == null ? ActionType.ADDED : ActionType.UPDATED, user);
            return savedReportTemplate;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(user.getTenantId(), emptyId(EntityType.REPORT_TEMPLATE), reportTemplate,
                    reportTemplate.getId() == null ? ActionType.ADDED : ActionType.UPDATED, user, e);
            throw e;
        }
    }

    @Override
    public void delete(ReportTemplate reportTemplate, User user) {
        ActionType actionType = ActionType.DELETED;
        ReportTemplateId reportTemplateId = reportTemplate.getId();
        try {
            reportTemplateService.deleteReportTemplate(user.getTenantId(), reportTemplateId);
            logEntityActionService.logEntityAction(user.getTenantId(), reportTemplateId, reportTemplate,
                    reportTemplate.getCustomerId(), actionType, user, reportTemplateId.getId().toString());

        } catch (Exception e) {
            logEntityActionService.logEntityAction(user.getTenantId(), emptyId(EntityType.REPORT_TEMPLATE),
                    actionType, user, e, reportTemplateId.getId().toString());
            throw e;
        }
    }
}
