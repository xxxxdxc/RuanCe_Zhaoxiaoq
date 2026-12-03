// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.transform;

import com.sconnect.server.common.msg.queue.RuleEngineException;
import com.sconnect.server.common.msg.queue.ScMsgCallback;

import java.util.concurrent.atomic.AtomicInteger;

public class MultipleScMsgsCallbackWrapper implements ScMsgCallbackWrapper {

    private final AtomicInteger scMsgsCallbackCount;
    private final ScMsgCallback callback;

    public MultipleScMsgsCallbackWrapper(int scMsgsCallbackCount, ScMsgCallback callback) {
        this.scMsgsCallbackCount = new AtomicInteger(scMsgsCallbackCount);
        this.callback = callback;
    }

    @Override
    public void onSuccess() {
        if (scMsgsCallbackCount.decrementAndGet() <= 0) {
            callback.onSuccess();
        }
    }

    @Override
    public void onFailure(Throwable t) {
        callback.onFailure(new RuleEngineException(t.getMessage(), t));
    }
}

