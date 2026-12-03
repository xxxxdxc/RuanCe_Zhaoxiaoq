// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent;

import io.grpc.Status;
import com.sconnect.server.gen.agent.v1.Hello;
import com.sconnect.server.service.agent.session.AgentSession;

import java.util.Optional;

public interface AgentSessionService {

    Optional<Status> onConnected(AgentSession session, Hello msg);

    void onCompleted(AgentSession session);

    void onError(AgentSession session);

}
