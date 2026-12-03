// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.js;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.script.api.ScScriptExecutionTask;

public class JsScriptExecutionTask extends ScScriptExecutionTask {

    public JsScriptExecutionTask(ListenableFuture<Object> resultFuture) {
        super(resultFuture);
    }

    @Override
    public void stop() {
        // do nothing
    }
}
