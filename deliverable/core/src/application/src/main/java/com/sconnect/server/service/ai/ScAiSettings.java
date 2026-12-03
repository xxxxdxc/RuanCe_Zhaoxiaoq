// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.sconnect.server.queue.util.ScCoreComponent;

@Getter
@Component
@ScCoreComponent
public class ScAiSettings {

    private final boolean enabled;
    private final int sseInactivityTimeoutSeconds;
    private final int sseLogMaxDataLength;

    public ScAiSettings(@Value("${ai.enabled:true}") boolean enabled,
                        @Value("${ai.sse.inactivity_timeout:600}") int sseInactivityTimeoutSeconds,
                        @Value("${ai.sse.log_max_data_length:150}") int sseLogMaxDataLength) {
        this.enabled = enabled;
        this.sseInactivityTimeoutSeconds = sseInactivityTimeoutSeconds;
        this.sseLogMaxDataLength = sseLogMaxDataLength;
    }

}
