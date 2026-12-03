// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.msg.inbound;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.agent.AgentFinalizeClaimService;
import com.sconnect.server.service.agent.AgentInboundMsgCtx;
import com.sconnect.server.service.agent.session.AgentSessionState;

@Component
@ScCoreComponent
@Slf4j
@RequiredArgsConstructor
public class FinalizeClaimMessageHandler implements AgentInboundMessageHandler {

    private final AgentFinalizeClaimService claimService;

    @Override
    public boolean canHandle(AgentInboundMsgCtx msgCtx) {
        return msgCtx.msg().hasFinalizeClaim();
    }

    @Override
    public void handle(AgentInboundMsgCtx msgCtx) {
        AgentSessionState state = msgCtx.sessionState();
        claimService.onFinalizeClaim(state.getAgent().getTenantId(), state.getAgentId(), msgCtx.msg().getFinalizeClaim());
    }
}
