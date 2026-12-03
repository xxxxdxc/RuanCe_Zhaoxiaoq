// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import lombok.Getter;

import java.util.Collections;
import java.util.Map;

public class ScExpressionCfCtx implements ScExpressionCfObject {

    @Getter
    private final Map<String, ScExpressionCfArg> args;
    @Getter
    private final long latestTs;

    public ScExpressionCfCtx(Map<String, ScExpressionCfArg> args, long latestTs) {
        this.args = Collections.unmodifiableMap(args);
        this.latestTs = latestTs != -1 ? latestTs : System.currentTimeMillis();
    }

    @Override
    public long memorySize() {
        return OBJ_SIZE;
    }
}
