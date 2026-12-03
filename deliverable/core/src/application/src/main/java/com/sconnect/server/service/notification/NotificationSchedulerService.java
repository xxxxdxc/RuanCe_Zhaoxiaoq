// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.notification;

import com.sconnect.server.common.data.id.NotificationRequestId;
import com.sconnect.server.common.data.id.TenantId;

public interface NotificationSchedulerService {

    void scheduleNotificationRequest(TenantId tenantId, NotificationRequestId notificationRequestId, long requestTs);

}
