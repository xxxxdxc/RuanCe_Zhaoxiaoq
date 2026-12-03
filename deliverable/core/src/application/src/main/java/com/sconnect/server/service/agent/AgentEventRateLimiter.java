// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.limits.RateLimitService;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.limit.LimitedApi;
import com.sconnect.server.common.msg.tools.ScRateLimitsException;
import com.sconnect.server.queue.util.ScCoreComponent;

@Service
@ScCoreComponent
@RequiredArgsConstructor
public class AgentEventRateLimiter {

    private final RateLimitService rateLimitService;

    public void checkOrThrow(TenantId tenantId, AgentId agentId) {
        if (!rateLimitService.checkRateLimit(LimitedApi.AGENT_EVENTS, tenantId)) {
            throw new ScRateLimitsException(EntityType.TENANT);
        }
        if (!rateLimitService.checkRateLimit(LimitedApi.AGENT_EVENTS_PER_AGENT, tenantId, agentId)) {
            throw new ScRateLimitsException(EntityType.AGENT);
        }
    }
}
