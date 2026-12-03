// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import com.sconnect.integration.api.IntegrationRateLimitService;
import com.sconnect.server.dao.event.EventService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.util.ScCoreComponent;

@ScCoreComponent
@Component
@Data
public class ConverterContextComponent {
    @Lazy
    @Autowired
    private EventService eventService;

    @Lazy
    @Autowired
    private ScServiceInfoProvider serviceInfoProvider;

    @Autowired
    private IntegrationRateLimitService rateLimitService;
}
