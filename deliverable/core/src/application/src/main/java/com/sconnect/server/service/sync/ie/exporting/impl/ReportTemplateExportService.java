// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.sync.ie.exporting.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.ReportTemplateId;
import com.sconnect.server.common.data.report.ReportTemplate;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesExportCtx;

import java.util.Set;

@Service
@ScCoreComponent
public class ReportTemplateExportService extends BaseEntityExportService<ReportTemplateId, ReportTemplate, EntityExportData<ReportTemplate>> {

    @Override
    protected void setRelatedEntities(EntitiesExportCtx<?> ctx, ReportTemplate reportTemplate, EntityExportData<ReportTemplate> exportData) {
        reportTemplate.setCustomerId(getExternalIdOrElseInternal(ctx, reportTemplate.getCustomerId()));
        for (JsonNode entityAlias : reportTemplate.getEntityAliasesConfig()) {
            replaceUuidsRecursively(ctx, entityAlias, Set.of("id"), null);
        }
        for (JsonNode dataSource : reportTemplate.getComponentDataSources()) {
            replaceUuidsRecursively(ctx, dataSource, Set.of("entityAliasId"), null);
        }
    }

    @Override
    public Set<EntityType> getSupportedEntityTypes() {
        return Set.of(EntityType.REPORT_TEMPLATE);
    }

}
