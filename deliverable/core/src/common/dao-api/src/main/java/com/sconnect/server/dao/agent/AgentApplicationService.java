// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.agent;

import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.common.data.agent.AgentApplicationInfo;
import com.sconnect.server.common.data.id.AgentAppEventId;
import com.sconnect.server.common.data.id.AgentApplicationId;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.entity.EntityDaoService;

import java.util.List;

public interface AgentApplicationService extends EntityDaoService {

    AgentApplication save(TenantId tenantId, AgentApplication agentApplication);
    AgentApplication saveWithRelatedEntity(TenantId tenantId, AgentApplication agentApplication, EntityId relatedEntityId);
    AgentApplication findById(TenantId tenantId, AgentApplicationId agentApplicationId);
    AgentApplication findByIdForUpdate(TenantId tenantId, AgentApplicationId agentApplicationId);
    AgentApplicationInfo findInfoById(TenantId tenantId, AgentApplicationId agentApplicationId);
    AgentApplication findByProjectName(TenantId tenantId, AgentId agentId, String projectName);
    AgentApplication findByEventId(TenantId tenantId, AgentAppEventId agentAppEventId);
    PageData<AgentApplication> findByAgentId(TenantId tenantId, AgentId agentId, PageLink pageLink);
    PageData<AgentApplicationInfo> findInfosByAgentId(TenantId tenantId, AgentId agentId, PageLink pageLink);
    PageData<AgentApplication> findByEntityGroupId(EntityGroupId groupId, PageLink pageLink);
    PageData<AgentApplication> findByEntityGroupIds(List<EntityGroupId> groupIds, PageLink pageLink);
    AgentApplication findByRelatedEntity(TenantId tenantId, EntityId entityId);
    List<EntityId> findManagedRelatedEntityIds(TenantId tenantId, EntityType relatedEntityType);

    PageData<EntityInfo> findRelatedEntityCandidates(TenantId tenantId, EntityType relatedEntityType, EntityId currentEntityId, PageLink pageLink);
    void delete(TenantId tenantId, AgentApplicationId agentApplicationId);
    void deleteByAgentId(TenantId tenantId, AgentId agentId);
    void promoteDesiredTemplate(TenantId tenantId, AgentApplicationId agentApplicationId);
    AgentApplication assignRelatedEntity(TenantId tenantId, AgentApplicationId agentApplicationId, EntityId relatedEntityId);
    AgentApplication unassignRelatedEntity(TenantId tenantId, AgentApplicationId agentApplicationId);

}
