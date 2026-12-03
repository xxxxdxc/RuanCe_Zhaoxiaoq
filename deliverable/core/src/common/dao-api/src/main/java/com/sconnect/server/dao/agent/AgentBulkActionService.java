// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.agent;

import com.sconnect.server.common.data.agent.AgentBulkAction;
import com.sconnect.server.common.data.agent.AgentBulkActionStatus;
import com.sconnect.server.common.data.id.AgentAppProfileId;
import com.sconnect.server.common.data.id.AgentBulkActionId;
import com.sconnect.server.common.data.id.AgentProfileId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.entity.EntityDaoService;

public interface AgentBulkActionService extends EntityDaoService {

    AgentBulkAction save(TenantId tenantId, AgentBulkAction bulkAction);

    AgentBulkAction findById(TenantId tenantId, AgentBulkActionId id);

    PageData<AgentBulkAction> findByAgentProfileId(TenantId tenantId, AgentProfileId agentProfileId, PageLink pageLink);

    PageData<AgentBulkAction> findByAgentProfileIdAndApplicationProfileId(TenantId tenantId,
                                                                         AgentProfileId agentProfileId,
                                                                         AgentAppProfileId applicationProfileId,
                                                                         PageLink pageLink);

    PageData<AgentBulkAction> findStuckBulkActions(long threshold, PageLink pageLink);

    int cleanUpExpiredBulkActions(long expirationTs, int batchSize);

    int failIfStillStuck(AgentBulkActionId id, AgentBulkActionStatus status, String errorMsg);
}
