// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent;

import lombok.Builder;
import com.sconnect.server.gen.agent.v1.AgentToServer;
import com.sconnect.server.service.agent.session.AgentSession;
import com.sconnect.server.service.agent.session.AgentSessionState;

@Builder
public record AgentInboundMsgCtx(
        AgentSession session,
        AgentToServer msg) {

    public AgentSessionState sessionState() {
        return session.getState();
    }
}
