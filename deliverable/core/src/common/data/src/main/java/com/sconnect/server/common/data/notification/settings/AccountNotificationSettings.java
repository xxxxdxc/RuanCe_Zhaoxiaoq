// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.notification.settings;

import lombok.Data;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.notification.NotificationDeliveryMethod;

import java.util.Set;

@Data
public class AccountNotificationSettings {

    private UserId userId;
    private Set<NotificationDeliveryMethod> allowedNotifications;

}
