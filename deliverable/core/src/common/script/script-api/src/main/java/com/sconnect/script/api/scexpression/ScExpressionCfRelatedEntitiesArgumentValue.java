// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;

@Data
public class ScExpressionCfRelatedEntitiesArgumentValue implements ScExpressionCfArg {

    private final Map<UUID, ScExpressionCfSingleValueArg> entityInputs;

    @JsonCreator
    public ScExpressionCfRelatedEntitiesArgumentValue(@JsonProperty("entityInputs") Map<UUID, ScExpressionCfSingleValueArg> values) {
        this.entityInputs = Collections.unmodifiableMap(values);
    }

    @Override
    public String getType() {
        return "RELATED_ENTITIES_ARGUMENT_VALUE";
    }

    @Override
    public long memorySize() {
        return OBJ_SIZE;
    }
}
