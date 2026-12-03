// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.ai.provider;

public sealed interface AiProviderConfig
        permits
        OpenAiProviderConfig, AzureOpenAiProviderConfig, GoogleAiGeminiProviderConfig,
        GoogleVertexAiGeminiProviderConfig, MistralAiProviderConfig, AnthropicProviderConfig,
        AmazonBedrockProviderConfig, GitHubModelsProviderConfig, OllamaProviderConfig {}
