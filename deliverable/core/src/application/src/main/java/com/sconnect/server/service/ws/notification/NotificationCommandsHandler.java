// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.notification;

import com.sconnect.server.service.ws.WebSocketSessionRef;
import com.sconnect.server.service.ws.notification.cmd.MarkAllNotificationsAsReadCmd;
import com.sconnect.server.service.ws.notification.cmd.MarkNotificationsAsReadCmd;
import com.sconnect.server.service.ws.notification.cmd.NotificationsCountSubCmd;
import com.sconnect.server.service.ws.notification.cmd.NotificationsSubCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.UnsubscribeCmd;

public interface NotificationCommandsHandler {

    void handleUnreadNotificationsSubCmd(WebSocketSessionRef sessionRef, NotificationsSubCmd cmd);

    void handleUnreadNotificationsCountSubCmd(WebSocketSessionRef sessionRef, NotificationsCountSubCmd cmd);

    void handleMarkAsReadCmd(WebSocketSessionRef sessionRef, MarkNotificationsAsReadCmd cmd);

    void handleMarkAllAsReadCmd(WebSocketSessionRef sessionRef, MarkAllNotificationsAsReadCmd cmd);

    void handleUnsubCmd(WebSocketSessionRef sessionRef, UnsubscribeCmd cmd);

}
