// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "type"
)
@JsonSubTypes({
        @JsonSubTypes.Type(value = ScExpressionCfSingleValueArg.class, name = "SINGLE_VALUE"),
        @JsonSubTypes.Type(value = ScExpressionCfTsRollingArg.class, name = "TS_ROLLING"),
        @JsonSubTypes.Type(value = ScExpressionCfGeofencingArg.class, name = "GEOFENCING_CF_ARGUMENT_VALUE"),
        @JsonSubTypes.Type(value = ScExpressionCfPropagationArg.class, name = "PROPAGATION_CF_ARGUMENT_VALUE"),
        @JsonSubTypes.Type(value = ScExpressionCfRelatedEntitiesArgumentValue.class, name = "RELATED_ENTITIES_ARGUMENT_VALUE")
})
public interface ScExpressionCfArg extends ScExpressionCfObject {

    @JsonIgnore
    String getType();

}
