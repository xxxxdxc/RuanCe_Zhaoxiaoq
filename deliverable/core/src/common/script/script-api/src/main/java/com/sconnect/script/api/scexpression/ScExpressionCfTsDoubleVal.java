// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import lombok.Data;

@Data
public class ScExpressionCfTsDoubleVal implements ScExpressionCfObject {

    public static final long OBJ_SIZE = 32L; // Approximate calculation;

    private final long ts;
    private final double value;

    @Override
    public long memorySize() {
        return OBJ_SIZE;
    }
}
