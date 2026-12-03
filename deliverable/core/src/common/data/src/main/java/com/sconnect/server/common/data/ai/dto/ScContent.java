// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.ai.dto;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import dev.langchain4j.data.message.Content;
import dev.langchain4j.data.message.TextContent;
import io.swagger.v3.oas.annotations.media.DiscriminatorMapping;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import static com.sconnect.server.common.data.ai.dto.ScContent.ScTextContent;

@Schema(
        discriminatorProperty = "contentType",
        discriminatorMapping = {
                @DiscriminatorMapping(value = "TEXT", schema = ScTextContent.class)
        }
)
@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "contentType",
        visible = true
)
@JsonSubTypes({
        @JsonSubTypes.Type(value = ScTextContent.class, name = "TEXT")
})
public sealed interface ScContent permits ScTextContent {

    ScContentType contentType();

    Content toLangChainContent();

    enum ScContentType {

        TEXT

    }

    @Schema(
            description = "Text-based content part of a user's prompt",
            allOf = ScContent.class
    )
    record ScTextContent(
            @NotBlank
            @Schema(
                    requiredMode = Schema.RequiredMode.REQUIRED,
                    description = "The text content",
                    example = "What is the weather like in Kyiv today?"
            )
            String text
    ) implements ScContent {

        @Override
        public ScContentType contentType() {
            return ScContentType.TEXT;
        }

        @Override
        public Content toLangChainContent() {
            return TextContent.from(text);
        }

    }

}
