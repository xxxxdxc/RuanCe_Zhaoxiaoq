// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.api;

import com.google.common.util.concurrent.FluentFuture;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import com.sconnect.server.common.data.ai.model.chat.AiChatModelConfig;
import com.sconnect.server.common.data.id.TenantId;

public interface RuleEngineAiChatModelService {

    <C extends AiChatModelConfig<C>> FluentFuture<ChatResponse> sendChatRequestAsync(
            TenantId tenantId, AiChatModelConfig<C> chatModelConfig, ChatRequest chatRequest
    );

}
