// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class ScExpressionCfSingleValueArg implements ScExpressionCfArg {

    private final long ts;
    private final Object value;

    @JsonCreator
    public ScExpressionCfSingleValueArg(
            @JsonProperty("ts") long ts,
            @JsonProperty("value") Object value
    ) {
        this.ts = ts;
        this.value = value;
    }

    @Override
    public long memorySize() {
        if (value instanceof String strValue) {
            return OBJ_SIZE + strValue.length();
        } else {
            return OBJ_SIZE;
        }
    }

    @Override
    public String getType() {
        return "SINGLE_VALUE";
    }

}
