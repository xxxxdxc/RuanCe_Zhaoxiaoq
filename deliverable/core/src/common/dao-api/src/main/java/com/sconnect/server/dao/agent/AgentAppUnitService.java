// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.agent;

import com.sconnect.server.common.data.agent.AgentAppUnit;
import com.sconnect.server.common.data.agent.AgentAppUnitFilter;
import com.sconnect.server.common.data.agent.AgentAppUnitInfo;
import com.sconnect.server.common.data.agent.AgentAppUnitType;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.common.data.id.AgentAppUnitId;
import com.sconnect.server.common.data.id.AgentApplicationId;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.entity.EntityDaoService;

import java.util.List;

public interface AgentAppUnitService extends EntityDaoService {

    AgentAppUnit saveAgentAppUnit(TenantId tenantId, AgentAppUnit agentAppUnit);
    AgentAppUnit saveAgentAppUnit(TenantId tenantId, AgentAppUnit agentAppUnit, AgentApplication agentApplication);
    AgentAppUnit findAgentAppUnitById(TenantId tenantId, AgentAppUnitId agentAppUnitId);
    AgentAppUnitInfo findAgentAppUnitInfoById(TenantId tenantId, AgentAppUnitId agentAppUnitId);
    AgentAppUnit findByAgentAndProjectAndIdentifier(TenantId tenantId, AgentId agentId, String projectName,
                                                   String identifier, AgentAppUnitType type);
    List<AgentAppUnit> findAgentAppUnitsByAgentAppId(TenantId tenantId, AgentApplicationId agentAppId);
    PageData<AgentAppUnit> findByFilter(AgentAppUnitFilter filter, PageLink pageLink);
    void deleteAgentAppUnit(TenantId tenantId, AgentAppUnitId agentAppUnitId);
    void deleteAgentAppUnit(TenantId tenantId, AgentAppUnitId agentAppUnitId, AgentApplication agentApplication);
    void deleteByAgentApplicationId(TenantId tenantId, AgentApplicationId agentAppId);

}
