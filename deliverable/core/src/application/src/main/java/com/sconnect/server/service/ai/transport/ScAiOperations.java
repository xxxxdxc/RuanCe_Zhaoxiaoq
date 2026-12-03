// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.transport;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.thingsboard.ai.common.client.TbAiClient;
import org.thingsboard.ai.common.client.TbAiClient.TbAiResponse;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.system.SystemSecurityService;

@Slf4j
@Component
@ScCoreComponent
@RequiredArgsConstructor
public class ScAiOperations {

    private final ChannelScAiOperations channelOperations;
    private final SystemSecurityService systemSecurityService;

    /**
     * For a call made on the user's behalf with no browser request at hand and no callback into SConnect.
     */
    public TbAiResponse execute(ScAiOperation operation, SecurityUser user, TbAiClient.TokenProvider tokenProvider) {
        String clientOrigin = systemSecurityService.getBaseUrl(user.getAuthority(), user.getTenantId(), user.getCustomerId(), null);
        return execute(operation, new ScAiTurnContext(user, null, null, tokenProvider, clientOrigin));
    }

    public TbAiResponse execute(ScAiOperation operation, ScAiTurnContext context) {
        try {
            return channelOperations.execute(operation, context);
        } catch (ScAiChannelUnavailableException e) {
            log.warn("[{}][{}] AI channel unavailable for '{}': {}", context.tenantId(), context.userId(), operation.type(), e.getMessage());
            return ChannelScAiOperations.failure("Service unavailable");
        } catch (ScAiChannelRejectedException e) {
            return ChannelScAiOperations.failure(e.getMessage());
        }
    }

}
