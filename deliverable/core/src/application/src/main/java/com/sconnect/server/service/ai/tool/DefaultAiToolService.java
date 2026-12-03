// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.tool;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.thingsboard.ai.common.channel.ChannelProtocol;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ai.ScAiService;
import com.sconnect.server.service.ai.transport.ScAiOperation;
import com.sconnect.server.service.ai.transport.ScAiOperations;
import com.sconnect.server.service.security.model.SecurityUser;

@Service
@ScCoreComponent
@RequiredArgsConstructor
class DefaultAiToolService implements AiToolService {

    private final ScAiService scAiService;
    private final ScAiOperations operations;

    @Override
    public JsonNode resolveToolApproval(JsonNode decision, SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.TOOL_APPROVAL_RESOLVE, decision), user, tokenProvider), user, false);
    }

}
