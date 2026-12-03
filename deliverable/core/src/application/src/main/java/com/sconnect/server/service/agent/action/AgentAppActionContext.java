// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.action;

import lombok.Value;
import com.sconnect.server.common.data.id.TenantId;

@Value
public class AgentAppActionContext {
    TenantId tenantId;
}
