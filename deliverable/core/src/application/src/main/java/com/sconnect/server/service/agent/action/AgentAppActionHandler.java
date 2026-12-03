// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.action;

import com.sconnect.server.common.data.agent.AgentAppEventActionType;
import com.sconnect.server.common.data.agent.AgentAppEventRequest;
import com.sconnect.server.common.data.agent.AgentApplication;

public interface AgentAppActionHandler {

    AgentAppEventActionType getActionType();

    void handle(AgentApplication application, AgentAppEventRequest request, AgentAppActionContext ctx);
}
