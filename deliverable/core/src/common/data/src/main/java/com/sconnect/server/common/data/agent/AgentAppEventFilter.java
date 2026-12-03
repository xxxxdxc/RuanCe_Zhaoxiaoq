// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.agent;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.id.AgentApplicationId;
import com.sconnect.server.common.data.id.TenantId;

@Data
@Builder
public class AgentAppEventFilter {

    private TenantId tenantId;
    private AgentApplicationId applicationId;
    private AgentAppEventActionType actionType;
    private AgentProcessingStatus processingStatus;

}
