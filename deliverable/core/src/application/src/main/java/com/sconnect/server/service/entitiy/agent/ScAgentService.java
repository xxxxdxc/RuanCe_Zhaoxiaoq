// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.agent;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.agent.Agent;
import com.sconnect.server.common.data.group.EntityGroup;

import java.util.List;

public interface ScAgentService {
    Agent save(Agent agent, User currentUser) throws Exception;
    Agent save(Agent agent, List<EntityGroup> entityGroups, User currentUser) throws Exception;
    void delete(Agent agent, User user);
}
