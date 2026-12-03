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
import com.sconnect.server.dao.Dao;

public interface AgentBulkActionDao extends Dao<AgentBulkAction> {

    int cleanUpExpiredBulkActions(long expirationTs, int batchSize);

    int failIfStillStuck(AgentBulkActionId id, AgentBulkActionStatus status, String errorMsg);

    PageData<AgentBulkAction> findStuckBulkActions(long threshold, PageLink pageLink);

    PageData<AgentBulkAction> findByAgentProfileId(TenantId tenantId, AgentProfileId profileId, PageLink pageLink);

    PageData<AgentBulkAction> findByAgentProfileIdAndApplicationProfileId(TenantId tenantId,
                                                                         AgentProfileId profileId,
                                                                         AgentAppProfileId applicationProfileId,
                                                                         PageLink pageLink);
}
