// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws;

import org.springframework.web.socket.CloseStatus;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.service.subscription.SubscriptionErrorCode;
import com.sconnect.server.service.ws.telemetry.cmd.v2.CmdUpdate;
import com.sconnect.server.service.ws.telemetry.sub.TelemetrySubscriptionUpdate;

/**
 * Created by ashvayka on 27.03.18.
 */
public interface WebSocketService {

    void handleSessionEvent(WebSocketSessionRef sessionRef, SessionEvent sessionEvent);

    void handleCommands(WebSocketSessionRef sessionRef, WsCommandsWrapper commandsWrapper);

    void sendUpdate(String sessionId, int cmdId, TelemetrySubscriptionUpdate update);

    void sendUpdate(String sessionId, CmdUpdate update);

    void sendError(WebSocketSessionRef sessionRef, int subId, SubscriptionErrorCode errorCode, String errorMsg);

    void close(String sessionId, CloseStatus status);

    void cleanupIfStale(TenantId tenantId, String sessionId);

}
