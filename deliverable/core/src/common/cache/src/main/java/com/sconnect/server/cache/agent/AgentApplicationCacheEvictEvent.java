// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.cache.agent;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.id.AgentApplicationId;

@Data
@RequiredArgsConstructor
public class AgentApplicationCacheEvictEvent {

    private final AgentApplicationId agentApplicationId;

}
