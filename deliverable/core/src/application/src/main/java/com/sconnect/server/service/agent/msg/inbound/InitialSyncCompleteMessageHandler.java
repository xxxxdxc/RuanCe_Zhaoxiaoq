// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.msg.inbound;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.service.agent.AgentAutoInstallService;
import com.sconnect.server.service.agent.AgentContextComponent;
import com.sconnect.server.service.agent.AgentInboundMsgCtx;

import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.locks.Lock;

@Component
@ScCoreComponent
@Slf4j
@RequiredArgsConstructor
public class InitialSyncCompleteMessageHandler implements AgentInboundMessageHandler {

    private final AgentAutoInstallService autoInstallService;
    private final AgentContextComponent agentCtx;
    private final AgentAppAutoInstallLockRegistry autoInstallLockRegistry;

    @Override
    public boolean canHandle(AgentInboundMsgCtx msgCtx) {
        return msgCtx.msg().hasInitialSyncComplete();
    }

    @Override
    public void handle(AgentInboundMsgCtx msgCtx) {
        TenantId tenantId = msgCtx.sessionState().getTenantId();
        AgentId agentId = msgCtx.sessionState().getAgentId();
        log.debug("[{}][{}] Received InitialSyncComplete, scheduling auto-install", tenantId, agentId);
        try {
            agentCtx.getAgentEventExecutor().execute(() -> runAutoInstall(tenantId, agentId));
        } catch (RejectedExecutionException e) {
            log.warn("[{}][{}] Failed to schedule auto-install: {}", tenantId, agentId, e.getMessage());
        }
    }

    private void runAutoInstall(TenantId tenantId, AgentId agentId) {
        Lock writeLock = autoInstallLockRegistry.forAgent(agentId).writeLock();
        writeLock.lock();
        try {
            autoInstallService.autoInstall(tenantId, agentId);
        } catch (Exception e) {
            log.error("[{}][{}] Auto-install failed", tenantId, agentId, e);
        } finally {
            writeLock.unlock();
        }
    }
}
