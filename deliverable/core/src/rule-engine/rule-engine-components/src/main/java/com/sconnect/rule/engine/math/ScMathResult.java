// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.math;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScMathResult {

    private ScMathArgumentType type;
    private String key;
    // 0 means integer, x > 0 means x decimal points after ".";
    private int resultValuePrecision;
    private boolean addToBody;
    private boolean addToMetadata;
    private String attributeScope;

}
