// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.chat;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import org.thingsboard.ai.common.channel.ChannelProtocol;
import org.thingsboard.ai.common.channel.ChatOperationRequest;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ai.ScAiService;
import com.sconnect.server.service.ai.transport.ScAiOperation;
import com.sconnect.server.service.ai.transport.ScAiOperations;
import com.sconnect.server.service.ai.transport.ScAiTransport;
import com.sconnect.server.service.ai.transport.ScAiTurnContext;
import com.sconnect.server.service.ai.transport.ScAiTurnLink;
import com.sconnect.server.service.security.model.SecurityUser;
import reactor.core.publisher.Flux;

import java.util.UUID;

@Service
@ScCoreComponent
@RequiredArgsConstructor
class DefaultAiChatService implements AiChatService {

    private static final JsonNode TOOL_CARDS = JacksonUtil.newObjectNode().put("toolCards", true);

    private final ScAiService scAiService;
    private final ScAiTransport scAiTransport;
    private final ScAiOperations operations;

    @Override
    public JsonNode createChat(JsonNode request, SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.CHAT_CREATE, new ChatOperationRequest(null, request)), user, tokenProvider), user, false);
    }

    @Override
    public void updateChat(UUID chatId, JsonNode request, SecurityUser user) {
        scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.CHAT_UPDATE, new ChatOperationRequest(chatId, request)), user, tokenProvider), user, false);
    }

    @Override
    public JsonNode listChats(SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.CHAT_LIST, null), user, tokenProvider), user, false);
    }

    @Override
    public JsonNode getChatMessages(UUID chatId, SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.CHAT_MESSAGES, new ChatOperationRequest(chatId, TOOL_CARDS)), user, tokenProvider), user, false);
    }

    @Override
    public void deleteChat(UUID chatId, SecurityUser user) {
        scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.CHAT_DELETE, new ChatOperationRequest(chatId, null)), user, tokenProvider), user, false);
    }

    @Override
    public Flux<ServerSentEvent<String>> sendChatMessage(
            UUID chatId, JsonNode request, String scAccessToken, String acceptLanguage, String clientOrigin,
            SecurityUser user
    ) {
        var link = new ScAiTurnLink();
        return scAiService.processStream(chatId, tokenProvider -> {
            var context = new ScAiTurnContext(user, scAccessToken, acceptLanguage, tokenProvider, clientOrigin);
            return scAiTransport.sendChatMessage(chatId, request, context, link);
        }, user, link, true);
    }

    @Override
    public Flux<ServerSentEvent<String>> resumeChat(UUID chatId, String scAccessToken, String acceptLanguage, String clientOrigin, SecurityUser user) {
        var link = new ScAiTurnLink();
        return scAiService.processStream(chatId, tokenProvider -> {
            var context = new ScAiTurnContext(user, scAccessToken, acceptLanguage, tokenProvider, clientOrigin);
            return scAiTransport.resumeChat(chatId, context, link);
        }, user, link, false);
    }

}
