// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.event;

import com.sconnect.server.common.data.agent.AgentAppEvent;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.common.data.id.AgentAppEventId;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.transport.TransportProtos.AgentAppEventNotificationProto;

public interface AgentEventProcessor {

    void onEventNotification(AgentAppEventNotificationProto notification);

    void resumeEventsOnReconnect(TenantId tenantId, AgentId agentId);

    void processNextEventForApp(TenantId tenantId, AgentId agentId, AgentApplication application);

    void processNextStepOrFinish(TenantId tenantId, AgentId agentId, AgentAppEvent event);

    void onError(TenantId tenantId, AgentId agentId, AgentAppEventId eventId, String errorMsg);

    void dispatchAllQueuedAppEvents(TenantId tenantId, AgentId agentId);
}
