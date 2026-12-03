// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.event;

import com.sconnect.server.common.data.agent.AgentAppEvent;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.common.data.agent.step.AgentAppStep;
import com.sconnect.server.common.data.id.AgentAppEventId;

public interface AgentEventResender {

    void resendCurrentStep(AgentAppEvent event, AgentApplication application, AgentAppStep step);

    void onError(AgentAppEventId eventId, AgentApplication application);
}
