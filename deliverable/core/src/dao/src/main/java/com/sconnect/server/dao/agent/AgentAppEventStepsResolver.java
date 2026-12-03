// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.agent;

import com.sconnect.server.common.data.agent.AgentAppEventActionType;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.common.data.agent.step.AgentAppStep;

import java.util.List;

public interface AgentAppEventStepsResolver {

    List<AgentAppStep> resolveAgentSteps(AgentAppEventActionType actionType);

    List<AgentAppStep> resolveSteps(AgentApplication app, AgentAppEventActionType actionType);
}
