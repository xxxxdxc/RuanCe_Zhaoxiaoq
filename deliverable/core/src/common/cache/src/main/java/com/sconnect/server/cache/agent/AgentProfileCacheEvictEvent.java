// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.cache.agent;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.id.TenantId;

@Data
@RequiredArgsConstructor
public class AgentProfileCacheEvictEvent {

    private final TenantId tenantId;
    private final String newName;
    private final String oldName;
    private final boolean defaultProfile;

}
