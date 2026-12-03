// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.template;

import com.sconnect.server.common.data.agent.template.AgentAppTemplate;
import com.sconnect.server.common.data.agent.AgentApplicationType;
import com.sconnect.server.common.data.agent.config.AgentAppConfigType;
import com.sconnect.server.common.data.id.TenantId;

import java.util.List;

public interface ScAgentAppTemplateService {

    List<AgentAppTemplate> findAll(TenantId tenantId);

    AgentAppTemplate findLatestByAppTypeAndConfigType(AgentApplicationType appType, AgentAppConfigType configType);

    List<AgentAppTemplate> findByAppTypeAndConfigType(AgentApplicationType appType, AgentAppConfigType configType);

    AgentAppTemplate findByAppTypeAndConfigTypeAndCurrentVersion(AgentApplicationType appType,
                                                                  AgentAppConfigType configType,
                                                                  String currentVersion);
}
