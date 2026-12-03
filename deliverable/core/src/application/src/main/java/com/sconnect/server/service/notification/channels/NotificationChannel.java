// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.notification.channels;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.notification.NotificationDeliveryMethod;
import com.sconnect.server.common.data.notification.targets.NotificationRecipient;
import com.sconnect.server.common.data.notification.template.DeliveryMethodNotificationTemplate;
import com.sconnect.server.service.notification.NotificationProcessingContext;

public interface NotificationChannel<R extends NotificationRecipient, T extends DeliveryMethodNotificationTemplate> {

    void sendNotification(R recipient, T processedTemplate, NotificationProcessingContext ctx) throws Exception;

    void check(TenantId tenantId) throws Exception;

    NotificationDeliveryMethod getDeliveryMethod();

}
