// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.agent;

import com.sconnect.server.common.data.agent.AgentAppUnit;
import com.sconnect.server.common.data.agent.AgentAppUnitFilter;
import com.sconnect.server.common.data.agent.AgentAppUnitInfo;
import com.sconnect.server.common.data.agent.AgentAppUnitType;
import com.sconnect.server.common.data.id.AgentAppUnitId;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;

import java.util.List;
import java.util.UUID;

public interface AgentAppUnitDao extends Dao<AgentAppUnit> {

    List<AgentAppUnit> findByAgentApplicationId(TenantId tenantId, UUID agentApplicationId);

    AgentAppUnit findByAgentAndProjectAndIdentifier(TenantId tenantId, AgentId agentId, String projectName,
                                                   String identifier, AgentAppUnitType type);

    AgentAppUnitInfo findAgentAppUnitInfoById(TenantId tenantId, AgentAppUnitId agentAppUnitId);

    PageData<AgentAppUnit> findByFilter(AgentAppUnitFilter filter, PageLink pageLink);

    void removeByAgentApplicationId(TenantId tenantId, UUID agentApplicationId);

}
