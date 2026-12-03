// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.cache.agent;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.id.AgentId;

@Data
@RequiredArgsConstructor
public class AgentCacheEvictEvent {

    private final AgentId agentId;
    private final String routingKey;
    private final String oldRoutingKey;

}
