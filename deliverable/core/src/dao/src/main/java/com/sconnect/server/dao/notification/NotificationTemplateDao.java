// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.notification;

import com.sconnect.server.common.data.id.NotificationTemplateId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.notification.NotificationType;
import com.sconnect.server.common.data.notification.template.NotificationTemplate;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.ExportableEntityDao;

import java.util.Collection;
import java.util.List;

public interface NotificationTemplateDao extends Dao<NotificationTemplate>, ExportableEntityDao<NotificationTemplateId, NotificationTemplate> {

    PageData<NotificationTemplate> findByTenantIdAndNotificationTypesAndPageLink(TenantId tenantId, List<NotificationType> notificationTypes, PageLink pageLink);

    int countByTenantIdAndNotificationTypes(TenantId tenantId, Collection<NotificationType> notificationTypes);

    void removeByTenantId(TenantId tenantId);

}
