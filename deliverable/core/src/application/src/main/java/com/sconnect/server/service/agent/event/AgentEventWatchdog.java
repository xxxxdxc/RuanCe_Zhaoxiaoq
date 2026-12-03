// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.event;

import com.sconnect.server.common.data.agent.AgentAppEvent;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.common.data.id.AgentAppEventId;
import com.sconnect.server.common.data.id.AgentId;

import java.util.concurrent.ScheduledExecutorService;

public interface AgentEventWatchdog {

    void schedule(AgentApplication application, AgentAppEvent event, AgentEventResender resender);

    void cancel(AgentId agentId, AgentAppEventId eventId);

    ScheduledExecutorService getScheduler();

}
