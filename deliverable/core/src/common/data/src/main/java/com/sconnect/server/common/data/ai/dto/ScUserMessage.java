// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.ai.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record ScUserMessage(
        @NotEmpty
        @Valid
        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "A list of content parts that make up the complete user prompt"
        )
        @ArraySchema(schema = @Schema(ref = "#/components/schemas/ScContent"))
        List<ScContent> contents
) {}
