// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.math;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScMathArgument {

    private String name;
    private ScMathArgumentType type;
    private String key;
    private String attributeScope;
    private Double defaultValue;

    public ScMathArgument(ScMathArgumentType type, String key) {
       this(key, type, key, null, null);
    }

    public ScMathArgument(String name, ScMathArgumentType type, String key) {
       this(name, type, key, null, null);
    }

}
