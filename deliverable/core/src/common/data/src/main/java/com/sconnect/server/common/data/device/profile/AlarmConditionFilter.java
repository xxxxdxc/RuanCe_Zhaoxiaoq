// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.device.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.Data;
import com.sconnect.server.common.data.query.EntityKeyValueType;
import com.sconnect.server.common.data.query.KeyFilterPredicate;
import com.sconnect.server.common.data.validation.NoXss;

import java.io.Serializable;

@Schema(hidden = true)
@Data
@Deprecated
public class AlarmConditionFilter implements Serializable {

    @Valid
    @Schema(description = "JSON object for specifying alarm condition by specific key")
    private AlarmConditionFilterKey key;
    @Schema(description = "String representation of the type of the value", example = "NUMERIC")
    private EntityKeyValueType valueType;
    @NoXss
    @Schema(description = "Value used in Constant comparison. For other types, such as TIME_SERIES or ATTRIBUTE, the predicate condition is used")
    private Object value;
    @Valid
    @Schema(description = "JSON object representing filter condition")
    private KeyFilterPredicate predicate;

}
