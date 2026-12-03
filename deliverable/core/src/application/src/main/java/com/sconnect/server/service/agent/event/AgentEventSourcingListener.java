// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.agent.AgentAppEvent;
import com.sconnect.server.common.data.agent.AgentProcessingStatus;
import com.sconnect.server.dao.agent.AgentApplicationService;
import com.sconnect.server.dao.eventsourcing.SaveEntityEvent;

@Slf4j
@Component
@ScCoreComponent
@RequiredArgsConstructor
public class AgentEventSourcingListener {

    private final ScClusterService scClusterService;
    private final AgentApplicationService agentApplicationService;

    @TransactionalEventListener(fallbackExecution = true)
    public void handleEvent(SaveEntityEvent<?> event) {
        if (!(event.getEntity() instanceof AgentAppEvent agentAppEvent) ||
                (agentAppEvent.getProcessingStatus() != null && agentAppEvent.getProcessingStatus() != AgentProcessingStatus.PENDING) ||
                !event.getCreated()) {
            return;
        }
        try {
            log.trace("[{}] AgentAppEvent SaveEntityEvent: {}", event.getTenantId(), agentAppEvent);
            if (agentAppEvent.getActionType() != null && agentAppEvent.getActionType().isAgentScoped()) {
                scClusterService.onAgentAppEvent(
                        agentAppEvent.getTenantId(),
                        agentAppEvent.getAgentId(),
                        agentAppEvent);
                return;
            }
            var application = agentApplicationService.findById(
                    agentAppEvent.getTenantId(),
                    agentAppEvent.getApplicationId());
            if (application != null) {
                scClusterService.onAgentAppEvent(
                        agentAppEvent.getTenantId(),
                        application.getAgentId(),
                        agentAppEvent);
            }
        } catch (Exception e) {
            log.error("[{}] Failed to process AgentAppEvent SaveEntityEvent: {}", event.getTenantId(), event, e);
        }
    }
}
