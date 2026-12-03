// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.agent;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.agent.AgentAppProfile;
import com.sconnect.server.common.data.agent.AppConfigMergeCtx;
import com.sconnect.server.common.data.agent.template.AgentAppTemplate;
import com.sconnect.server.common.data.id.TenantId;

public interface ScAgentAppProfileService {

    AgentAppProfile save(AgentAppProfile profile, User currentUser) throws Exception;

    void delete(AgentAppProfile profile, User user);

    AgentAppProfile mergeForPreview(TenantId tenantId, AgentAppProfile appProfile, AppConfigMergeCtx ctx);

    AgentAppProfile createFromTemplate(TenantId tenantId, AgentAppTemplate template, String composeType, String baseUrl, User user) throws Exception;
}
