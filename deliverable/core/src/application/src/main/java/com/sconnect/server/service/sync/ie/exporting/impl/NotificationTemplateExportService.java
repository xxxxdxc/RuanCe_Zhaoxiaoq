// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.sync.ie.exporting.impl;

import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.NotificationTemplateId;
import com.sconnect.server.common.data.notification.template.NotificationTemplate;
import com.sconnect.server.common.data.notification.template.NotificationTemplateConfig;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesExportCtx;

import java.util.Set;

@Service
@ScCoreComponent
public class NotificationTemplateExportService extends BaseEntityExportService<NotificationTemplateId, NotificationTemplate, EntityExportData<NotificationTemplate>> {

    @Override
    protected void setRelatedEntities(EntitiesExportCtx<?> ctx, NotificationTemplate notificationTemplate, EntityExportData<NotificationTemplate> exportData) {
        NotificationTemplateConfig configuration = notificationTemplate.getConfiguration();
        if (configuration.getReportTemplateId() != null) { // TODO: add test when report template VC is implemented
            configuration.setReportTemplateId(getExternalIdOrElseInternal(ctx, configuration.getReportTemplateId()));
        }
        if (configuration.getUserId() != null) {
            configuration.setUserId(ctx.getUser().getId());
        }
    }

    @Override
    public Set<EntityType> getSupportedEntityTypes() {
        return Set.of(EntityType.NOTIFICATION_TEMPLATE);
    }

}
