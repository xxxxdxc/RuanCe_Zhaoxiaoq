// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.cache.agent;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.agent.AgentAppUnitType;
import com.sconnect.server.common.data.id.AgentAppUnitId;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.common.data.id.TenantId;

@Data
@RequiredArgsConstructor
public class AgentAppUnitCacheEvictEvent {

    private final AgentAppUnitId agentAppUnitId;
    private final TenantId tenantId;
    private final AgentId agentId;
    private final String projectName;
    private final String identifier;
    private final AgentAppUnitType type;
    private final boolean deleted;

}
