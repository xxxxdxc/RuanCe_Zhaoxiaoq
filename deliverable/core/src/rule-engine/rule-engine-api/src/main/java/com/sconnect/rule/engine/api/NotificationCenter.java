// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.api;

import com.google.common.util.concurrent.FutureCallback;
import com.sconnect.server.common.data.id.NotificationId;
import com.sconnect.server.common.data.id.NotificationRequestId;
import com.sconnect.server.common.data.id.NotificationTargetId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.notification.NotificationDeliveryMethod;
import com.sconnect.server.common.data.notification.NotificationRequest;
import com.sconnect.server.common.data.notification.NotificationRequestStats;
import com.sconnect.server.common.data.notification.NotificationType;
import com.sconnect.server.common.data.notification.info.GeneralNotificationInfo;
import com.sconnect.server.common.data.notification.info.NotificationInfo;
import com.sconnect.server.common.data.notification.targets.platform.UsersFilter;
import com.sconnect.server.common.data.notification.template.NotificationTemplate;

import java.util.List;

public interface NotificationCenter {

    NotificationRequest processNotificationRequest(TenantId tenantId, NotificationRequest notificationRequest, FutureCallback<NotificationRequestStats> callback);

    void sendGeneralWebNotification(TenantId tenantId, UsersFilter recipients, NotificationTemplate template, GeneralNotificationInfo info);

    void sendSystemNotification(TenantId tenantId, NotificationTargetId targetId, NotificationType type, NotificationInfo info);

    void deleteNotificationRequest(TenantId tenantId, NotificationRequestId notificationRequestId);

    void markNotificationAsRead(TenantId tenantId, UserId recipientId, NotificationId notificationId);

    void markAllNotificationsAsRead(TenantId tenantId, NotificationDeliveryMethod deliveryMethod, UserId recipientId);

    void deleteNotification(TenantId tenantId, UserId recipientId, NotificationId notificationId);

    List<NotificationDeliveryMethod> getAvailableDeliveryMethods(TenantId tenantId);

}
