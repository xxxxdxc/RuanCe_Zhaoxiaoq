// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.agent;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.agent.AgentProfile;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.AgentAppProfileId;

import java.util.List;

public interface ScAgentProfileService {

    AgentProfile save(AgentProfile agentProfile, User currentUser) throws Exception;

    AgentProfile save(AgentProfile agentProfile, List<AgentAppProfileId> appProfileIds, User currentUser) throws Exception;

    void assignAppProfiles(AgentProfile agentProfile, List<AgentAppProfileId> appProfileIds, User currentUser) throws Exception;

    void setAppProfileRelatesOnAutoDiscovery(AgentProfile agentProfile, AgentAppProfileId appProfileId, boolean enable, User user) throws SconnectException;

    void delete(AgentProfile agentProfile, User user);

    AgentProfile setDefaultAgentProfile(AgentProfile agentProfile, AgentProfile previousDefaultAgentProfile, User user) throws SconnectException;
}
