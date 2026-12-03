// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.notification;

import lombok.Data;
import com.sconnect.server.common.data.notification.template.DeliveryMethodNotificationTemplate;

import java.util.Collection;
import java.util.Map;

@Data
public class NotificationRequestPreview {

    private Map<NotificationDeliveryMethod, DeliveryMethodNotificationTemplate> processedTemplates;
    private int totalRecipientsCount;
    private Map<String, Integer> recipientsCountByTarget;
    private Collection<String> recipientsPreview;

}
