// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import lombok.Data;

import java.util.HashMap;
import java.util.Map;

@Data
public class ScExpressionScript {

    private final String scriptBody;
    private final String[] argNames;

    public Map createVars(Object[] args) {
        if (args == null || args.length != argNames.length) {
            throw new IllegalArgumentException("Invalid number of argument values");
        }
        var result = new HashMap<>();
        for (int i = 0; i < argNames.length; i++) {
            result.put(argNames[i], args[i]);
        }
        return result;
    }
}
