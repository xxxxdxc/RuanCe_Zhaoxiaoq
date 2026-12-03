// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.dashboard;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.queue.util.ScCoreComponent;
import org.thingsboard.ai.common.channel.ChannelProtocol;
import org.thingsboard.ai.common.channel.DashboardOperationRequest;
import com.sconnect.server.service.ai.ScAiService;
import com.sconnect.server.service.ai.transport.ScAiOperation;
import com.sconnect.server.service.ai.transport.ScAiOperations;
import com.sconnect.server.service.ai.transport.ScAiTurnContext;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.UUID;

@Service
@ScCoreComponent
@RequiredArgsConstructor
class DefaultAiDeviceDashboardService implements AiDeviceDashboardService {

    private final ScAiService scAiService;
    private final ScAiOperations operations;

    @Override
    public JsonNode generateDashboard(UUID deviceId, JsonNode request, String scAccessToken, String clientOrigin, SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.DASHBOARD_GENERATE, new DashboardOperationRequest(deviceId, request)),
                new ScAiTurnContext(user, scAccessToken, null, tokenProvider, clientOrigin)), user);
    }

}
