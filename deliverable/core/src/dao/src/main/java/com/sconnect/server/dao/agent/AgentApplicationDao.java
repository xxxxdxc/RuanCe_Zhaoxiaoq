// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.agent;

import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.common.data.agent.AgentApplicationInfo;
import com.sconnect.server.common.data.id.AgentApplicationId;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.TenantEntityDao;

import java.util.List;
import java.util.UUID;

public interface AgentApplicationDao extends Dao<AgentApplication>, TenantEntityDao<AgentApplication> {

    void removeByAgentId(TenantId tenantId, UUID agentId);

    AgentApplication findByIdForUpdate(TenantId tenantId, UUID id);

    List<AgentApplication> findByAgentId(TenantId tenantId, UUID agentId);

    PageData<AgentApplication> findByAgentId(TenantId tenantId, UUID agentId, PageLink pageLink);

    AgentApplication findByProjectName(TenantId tenantId, AgentId agentId, String projectName);

    AgentApplication findByEventId(TenantId tenantId, UUID eventId);

    AgentApplicationInfo findInfoById(TenantId tenantId, UUID id);

    PageData<AgentApplicationInfo> findInfosByAgentId(TenantId tenantId, UUID agentId, PageLink pageLink);

    PageData<AgentApplicationInfo> findByApplicationProfileIdAndAgentProfileId(TenantId tenantId, UUID profileId, UUID agentProfileId, PageLink pageLink);

    PageData<AgentApplication> findByEntityGroupId(UUID groupId, PageLink pageLink);

    PageData<AgentApplication> findByEntityGroupIds(List<UUID> groupIds, PageLink pageLink);

    AgentApplication findByRelatedEntity(TenantId tenantId, UUID relatedEntityId);

    List<UUID> findManagedRelatedEntityIds(TenantId tenantId, String relatedEntityType);

    PageData<EntityInfo> findRelatedEntityCandidates(TenantId tenantId, EntityType relatedEntityType, UUID currentEntityId, PageLink pageLink);

    int promoteDesiredTemplate(TenantId tenantId, AgentApplicationId applicationId, String templateVersion);

}
