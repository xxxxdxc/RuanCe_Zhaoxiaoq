// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.mqtt.limits;

import lombok.Data;
import com.sconnect.server.common.data.TransportPayloadType;

@Data
public class SessionLimits {

    private int maxPayloadSize;
    private int maxInflightMessages;
    private SessionRateLimits rateLimits;

    public record SessionRateLimits(String messages, String telemetryMessages, String telemetryDataPoints) {}
}
