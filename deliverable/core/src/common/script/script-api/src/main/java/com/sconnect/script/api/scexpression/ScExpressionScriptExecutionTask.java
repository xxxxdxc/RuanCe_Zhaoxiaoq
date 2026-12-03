// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import com.google.common.util.concurrent.ListenableFuture;
import org.mvel2.ExecutionContext;
import com.sconnect.script.api.ScScriptExecutionTask;


public class ScExpressionScriptExecutionTask extends ScScriptExecutionTask {

    private final ExecutionContext context;

    public ScExpressionScriptExecutionTask(ExecutionContext context, ListenableFuture<Object> resultFuture) {
        super(resultFuture);
        this.context = context;
    }

    @Override
    public void stop(){
        context.stop();
    }
}
