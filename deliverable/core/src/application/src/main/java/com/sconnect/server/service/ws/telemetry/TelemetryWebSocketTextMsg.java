// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.telemetry;

import lombok.Data;
import com.sconnect.server.service.ws.WebSocketSessionRef;

/**
 * Created by ashvayka on 27.03.18.
 */
@Data
public class TelemetryWebSocketTextMsg {

    private final WebSocketSessionRef sessionRef;
    private final String payload;

}
