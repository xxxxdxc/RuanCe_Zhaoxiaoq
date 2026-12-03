// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.action;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.agent.AgentAppEventActionType;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.common.data.agent.AgentAppEventRequest;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.dao.agent.AgentAppEventService;

@Component
@ScCoreComponent
@RequiredArgsConstructor
public class DeleteAppActionHandler implements AgentAppActionHandler {

    private final AgentAppEventService appEventService;

    @Override
    public AgentAppEventActionType getActionType() {
        return AgentAppEventActionType.DELETE;
    }

    @Override
    public void handle(AgentApplication application, AgentAppEventRequest request, AgentAppActionContext ctx) {
        appEventService.deleteAllPendingByApplicationId(application.getId());
        application.setPendingDeletion(true);
    }
}
