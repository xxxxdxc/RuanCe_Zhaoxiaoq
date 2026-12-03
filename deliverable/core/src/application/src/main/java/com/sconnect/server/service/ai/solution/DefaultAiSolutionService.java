// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.solution;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.thingsboard.ai.common.data.solution.SolutionStep;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.exception.SconnectRuntimeException;
import com.sconnect.server.common.data.util.CollectionsUtil;
import com.sconnect.server.queue.util.ScCoreComponent;
import org.thingsboard.ai.common.channel.ChannelProtocol;
import org.thingsboard.ai.common.channel.SolutionChatRequest;
import org.thingsboard.ai.common.channel.SolutionDataRequest;
import org.thingsboard.ai.common.channel.SolutionOperationRequest;
import org.thingsboard.ai.common.channel.SolutionStepRequest;
import com.sconnect.server.service.ai.ScAiService;
import com.sconnect.server.service.ai.transport.ScAiOperation;
import com.sconnect.server.service.ai.transport.ScAiOperations;
import com.sconnect.server.service.ai.transport.ScAiTurnContext;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.List;
import java.util.UUID;

@Service
@ScCoreComponent
@RequiredArgsConstructor
public class DefaultAiSolutionService implements AiSolutionService {

    private final ScAiService scAiService;
    private final ScAiOperations operations;

    @Override
    public JsonNode startNew(SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.SOLUTION_START, null), user, tokenProvider), user, false);
    }

    @Override
    public JsonNode getSolution(UUID solutionId, SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.SOLUTION_GET, new SolutionOperationRequest(solutionId)), user, tokenProvider), user, false);
    }

    @Override
    public JsonNode getSolutions(SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.SOLUTION_LIST, null), user, tokenProvider), user, false);
    }

    @Override
    public JsonNode chat(UUID solutionId, SolutionStep step, String message, List<UUID> resources, SecurityUser user) {
        String text = StringUtils.defaultString(message);
        List<UUID> attached = CollectionsUtil.isEmpty(resources) ? null : resources;
        if (StringUtils.isBlank(text) && attached == null) {
            throw new SconnectRuntimeException("Message cannot be blank", SconnectErrorCode.BAD_REQUEST_PARAMS);
        }
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.SOLUTION_CHAT, new SolutionChatRequest(solutionId, step, text, attached)), user, tokenProvider), user);
    }

    @Override
    public JsonNode createSolution(UUID solutionId, SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.SOLUTION_CREATE, new SolutionOperationRequest(solutionId)), user, tokenProvider), user);
    }

    @Override
    public JsonNode updateData(UUID solutionId, String dataKey, JsonNode value, SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.SOLUTION_DATA_UPDATE, new SolutionDataRequest(solutionId, dataKey, value)), user, tokenProvider), user);
    }

    @Override
    public void clearStep(UUID solutionId, SolutionStep step, SecurityUser user) {
        scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.SOLUTION_STEP_CLEAR, new SolutionStepRequest(solutionId, step)), user, tokenProvider), user, false);
    }

    @Override
    public JsonNode installSolution(UUID solutionId, String scAccessToken, String clientOrigin, SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.SOLUTION_INSTALL, new SolutionOperationRequest(solutionId)),
                new ScAiTurnContext(user, scAccessToken, null, tokenProvider, clientOrigin)), user, false);
    }

    @Override
    public JsonNode uninstallSolution(UUID solutionId, String scAccessToken, String clientOrigin, SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.SOLUTION_UNINSTALL, new SolutionOperationRequest(solutionId)),
                new ScAiTurnContext(user, scAccessToken, null, tokenProvider, clientOrigin)), user, false);
    }

    @Override
    public void deleteSolution(UUID solutionId, SecurityUser user) {
        scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.SOLUTION_DELETE, new SolutionOperationRequest(solutionId)), user, tokenProvider), user, false);
    }

}
