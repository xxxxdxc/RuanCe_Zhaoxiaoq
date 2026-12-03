// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.ai;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.langchain4j.model.chat.request.ResponseFormat;
import dev.langchain4j.model.chat.request.ResponseFormatType;
import jakarta.validation.constraints.NotNull;
import com.sconnect.server.common.data.ai.model.chat.AiChatModelConfig;
import com.sconnect.server.common.data.validation.ValidJsonSchema;

import static com.sconnect.rule.engine.ai.ScResponseFormat.ScJsonResponseFormat;
import static com.sconnect.rule.engine.ai.ScResponseFormat.ScJsonSchemaResponseFormat;
import static com.sconnect.rule.engine.ai.ScResponseFormat.ScTextResponseFormat;

@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "type"
)
@JsonSubTypes({
        @JsonSubTypes.Type(value = ScTextResponseFormat.class, name = "TEXT"),
        @JsonSubTypes.Type(value = ScJsonResponseFormat.class, name = "JSON"),
        @JsonSubTypes.Type(value = ScJsonSchemaResponseFormat.class, name = "JSON_SCHEMA")
})
public sealed interface ScResponseFormat permits ScTextResponseFormat, ScJsonResponseFormat, ScJsonSchemaResponseFormat {

    ScResponseFormatType type();

    boolean isSupportedBy(AiChatModelConfig<?> modelConfig);

    ResponseFormat toLangChainResponseFormat();

    enum ScResponseFormatType {

        TEXT,
        JSON,
        JSON_SCHEMA

    }

    record ScTextResponseFormat() implements ScResponseFormat {

        @Override
        public ScResponseFormatType type() {
            return ScResponseFormatType.TEXT;
        }

        @Override
        public boolean isSupportedBy(AiChatModelConfig<?> modelConfig) {
            return true;
        }

        @Override
        public ResponseFormat toLangChainResponseFormat() {
            return ResponseFormat.TEXT;
        }

    }

    record ScJsonResponseFormat() implements ScResponseFormat {

        @Override
        public ScResponseFormatType type() {
            return ScResponseFormatType.JSON;
        }

        @Override
        public boolean isSupportedBy(AiChatModelConfig<?> modelConfig) {
            return modelConfig.supportsSchemalessJsonOutput();
        }

        @Override
        public ResponseFormat toLangChainResponseFormat() {
            return ResponseFormat.JSON;
        }

    }

    record ScJsonSchemaResponseFormat(@NotNull @ValidJsonSchema ObjectNode schema) implements ScResponseFormat {

        @Override
        public ScResponseFormatType type() {
            return ScResponseFormatType.JSON_SCHEMA;
        }

        @Override
        public boolean isSupportedBy(AiChatModelConfig<?> modelConfig) {
            return modelConfig.supportsJsonSchemaOutput();
        }

        @Override
        public ResponseFormat toLangChainResponseFormat() {
            return ResponseFormat.builder()
                    .type(ResponseFormatType.JSON)
                    .jsonSchema(Langchain4jJsonSchemaAdapter.fromObjectNode(schema))
                    .build();
        }

    }

}
