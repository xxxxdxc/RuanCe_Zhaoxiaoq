// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.install;

import jakarta.servlet.http.HttpServletRequest;
import com.sconnect.server.common.data.agent.Agent;
import com.sconnect.server.common.data.agent.AgentInstructions;
import com.sconnect.server.common.data.agent.AgentProfile;

public interface AgentInstallInstructionsService {

    AgentInstructions getInstallInstructions(Agent agent, String method, HttpServletRequest request);

    AgentInstructions getProvisionInstructions(AgentProfile profile, String method, HttpServletRequest request);

}
