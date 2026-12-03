// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.msg.inbound;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.agent.AgentAppUnitService;
import com.sconnect.server.dao.agent.AgentApplicationService;
import com.sconnect.server.gen.agent.v1.ProjectStateSync;
import com.sconnect.server.service.agent.AgentInboundMsgCtx;

@Component
@ScCoreComponent
@Slf4j
@RequiredArgsConstructor
public class ComposeProjectRemovedMessageHandler implements AgentInboundMessageHandler {

    private final AgentAppUnitService agentAppUnitService;
    private final AgentApplicationService appService;

    @Override
    public boolean canHandle(AgentInboundMsgCtx msgCtx) {
        var msg = msgCtx.msg();
        return msg.hasProjectSync() && msg.getProjectSync().getRemoved();
    }

    @Override
    public void handle(AgentInboundMsgCtx msgCtx) {
        TenantId tenantId = msgCtx.sessionState().getTenantId();
        AgentId agentId = msgCtx.sessionState().getAgentId();
        ProjectStateSync projectSync = msgCtx.msg().getProjectSync();

        try {
            AgentApplication app = appService.findByProjectName(tenantId, agentId, projectSync.getProjectName());
            if (app == null) {
                return;
            }
            log.trace("[{}][{}] Processing project removal [{}]", tenantId, agentId, projectSync.getProjectName());
            agentAppUnitService.deleteByAgentApplicationId(tenantId, app.getId());
        } catch (Exception e) {
            log.error("[{}][{}] Failed to process project removal for project: {}", tenantId, agentId, projectSync.getProjectName(), e);
        }
    }
}
