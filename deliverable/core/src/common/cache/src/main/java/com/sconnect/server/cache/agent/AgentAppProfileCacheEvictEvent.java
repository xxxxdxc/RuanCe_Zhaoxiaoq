// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.cache.agent;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.id.AgentAppProfileId;

@Data
@RequiredArgsConstructor
public class AgentAppProfileCacheEvictEvent {

    private final AgentAppProfileId profileId;

}
