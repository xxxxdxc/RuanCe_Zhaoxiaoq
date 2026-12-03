// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class ScExpressionCfGeofencingArg implements ScExpressionCfArg {

    private final Object value;

    @JsonCreator
    public ScExpressionCfGeofencingArg(@JsonProperty("value") Object value) {
        this.value = value;
    }

    @Override
    public String getType() {
        return "GEOFENCING_CF_ARGUMENT_VALUE";
    }


    @Override
    public long memorySize() {
        return OBJ_SIZE;
    }

}
