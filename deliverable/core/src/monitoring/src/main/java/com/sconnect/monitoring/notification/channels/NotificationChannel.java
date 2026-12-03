// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.monitoring.notification.channels;

import com.sconnect.monitoring.data.notification.Notification;

public interface NotificationChannel {

    void sendNotification(String message, Notification notification);

}
