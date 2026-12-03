// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.housekeeper.processor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.thingsboard.ai.common.client.TbAiClient;
import org.thingsboard.ai.common.client.TbAiClient.TbAiResponse;
import com.sconnect.server.common.data.housekeeper.HousekeeperTask;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.service.ai.ScAiTokenProvider;
import com.sconnect.server.service.ai.ScAiTokenProviderFactory;
import com.sconnect.server.service.ai.transport.ScAiOperation;
import com.sconnect.server.service.ai.transport.ScAiOperations;
import com.sconnect.server.service.ai.transport.ScAiTurnContext;
import com.sconnect.server.service.security.system.SystemSecurityService;

import java.util.Optional;

@Slf4j
@RequiredArgsConstructor
public abstract class AiDataDeletionTaskProcessor extends HousekeeperTaskProcessor<HousekeeperTask> {

    private final Optional<ScAiTokenProvider> tokenProvider;
    private final ScAiOperations operations;
    private final SystemSecurityService systemSecurityService;

    @Override
    public void process(HousekeeperTask task) throws Exception {
        ScAiTokenProvider tokenProvider = this.tokenProvider.orElseThrow(() ->
                new IllegalStateException("AI token provider is not configured"));
        if (!tokenProvider.isTokenAvailable()) {
            log.debug("Skipping {}: AI token is not available", task.getDescription());
            return;
        }
        UserId userId = new UserId(task.getEntityId().getId());
        TbAiClient.TokenProvider scopedTokenProvider = ScAiTokenProviderFactory.idScoped(tokenProvider, task.getTenantId(), userId);
        TbAiResponse response = operations.execute(
                new ScAiOperation(operationType(), null),
                ScAiTurnContext.background(task.getTenantId(), userId, scopedTokenProvider, systemSecurityService.getBaseUrl(task.getTenantId(), null, null)));
        if (!response.isSuccess()) {
            throw new RuntimeException(response.getError());
        }
    }

    protected abstract String operationType();

}
