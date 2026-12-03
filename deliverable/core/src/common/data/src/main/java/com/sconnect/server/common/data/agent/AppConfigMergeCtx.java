// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.agent.template.AgentAppTemplate;
import com.sconnect.server.common.data.id.EntityId;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AppConfigMergeCtx {

    private AgentAppTemplate template;
    private String selectedComposeType;
    private EntityId relatedEntityId;
    private boolean setHostValues;
    private AgentAppEventActionType actionType;
    private String baseUrl;

    public static AppConfigMergeCtx empty() {
        return new AppConfigMergeCtx();
    }
}
