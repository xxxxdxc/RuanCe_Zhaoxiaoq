// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.agent;

import com.sconnect.server.common.data.agent.AgentInfo;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;

import java.util.List;
import java.util.UUID;

public interface AgentInfoDao extends Dao<AgentInfo> {

    AgentInfo findAgentInfoById(TenantId tenantId, UUID agentId);

    List<AgentInfo> findAgentInfosByTenantIdAndIds(UUID tenantId, List<UUID> agentIds);

    PageData<AgentInfo> findAgentInfosByTenantId(UUID tenantId, PageLink pageLink);

    PageData<AgentInfo> findAgentInfosByTenantIdAndCustomerId(UUID tenantId, UUID customerId, PageLink pageLink);
}
