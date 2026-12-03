// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent;

import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.gen.agent.v1.ServerToAgent;
import com.sconnect.server.gen.transport.TransportProtos.LogStreamRequestProto;

public interface AgentRpcService {

    boolean push(AgentId agentId, ServerToAgent msg) throws AgentSessionNotFoundException;
    void processLogStreamRequest(LogStreamRequestProto req);
    void stopLogStream(AgentId agentId, String projectName, String unitIdentifier);
}
