// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class ScExpressionCfPropagationArg implements ScExpressionCfArg {

    private final Object value;

    @JsonCreator
    public ScExpressionCfPropagationArg(@JsonProperty("value") Object value) {
        this.value = value;
    }

    @Override
    public String getType() {
        return "PROPAGATION_CF_ARGUMENT_VALUE";
    }

    @Override
    public long memorySize() {
        return OBJ_SIZE;
    }

}
