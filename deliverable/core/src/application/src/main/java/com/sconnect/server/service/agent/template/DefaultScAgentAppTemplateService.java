// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.template;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.agent.template.AgentAppTemplate;
import com.sconnect.server.common.data.agent.AgentApplicationType;
import com.sconnect.server.common.data.agent.config.AgentAppConfigType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.sql.agent.AppTemplateRegistry;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.List;

@Service
@ScCoreComponent
@RequiredArgsConstructor
@Slf4j
public class DefaultScAgentAppTemplateService implements ScAgentAppTemplateService {

    private final AppTemplateRegistry templateRegistry;

    @Override
    public List<AgentAppTemplate> findAll(TenantId tenantId) {
        return templateRegistry.all();
    }

    @Override
    public AgentAppTemplate findLatestByAppTypeAndConfigType(AgentApplicationType appType, AgentAppConfigType configType) {
        return templateRegistry.latest(appType, configType);
    }

    @Override
    public List<AgentAppTemplate> findByAppTypeAndConfigType(AgentApplicationType appType, AgentAppConfigType configType) {
        return templateRegistry.list(appType, configType);
    }

    @Override
    public AgentAppTemplate findByAppTypeAndConfigTypeAndCurrentVersion(AgentApplicationType appType,
                                                                        AgentAppConfigType configType,
                                                                        String currentVersion) {
        return templateRegistry.get(appType, configType, currentVersion);
    }
}
