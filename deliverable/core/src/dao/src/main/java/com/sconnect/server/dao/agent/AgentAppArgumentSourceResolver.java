// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.agent;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.common.data.agent.config.AgentAppArgumentSource;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.owner.OwnerService;

@Service
@RequiredArgsConstructor
public class AgentAppArgumentSourceResolver {

    private final OwnerService ownerService;
    private final AgentAppRelationService agentAppRelationService;

    public EntityId resolveContextSource(TenantId tenantId, AgentApplication application, AgentAppArgumentSource sourceType) {
        return switch (sourceType) {
            case AGENT -> application.getAgentId();
            case OWNER -> ownerService.getOwner(tenantId, application.getAgentId());
            case RELATED_ENTITY -> resolveRelatedEntity(tenantId, application);
            case TENANT -> tenantId;
            default -> null;
        };
    }

    private EntityId resolveRelatedEntity(TenantId tenantId, AgentApplication application) {
        EntityId related = agentAppRelationService.findRelatedEntity(tenantId, application);
        return related != null ? related : agentAppRelationService.findRelatedEntityByConfig(tenantId, application);
    }

}
