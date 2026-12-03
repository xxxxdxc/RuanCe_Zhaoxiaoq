// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.common;

import com.sconnect.server.common.msg.queue.RuleEngineException;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;

import java.util.concurrent.atomic.AtomicInteger;

public class MultipleScQueueCallbackWrapper implements ScQueueCallback {

    private final AtomicInteger scQueueCallbackCount;
    private final ScQueueCallback callback;

    public MultipleScQueueCallbackWrapper(int scQueueCallbackCount, ScQueueCallback callback) {
        this.scQueueCallbackCount = new AtomicInteger(scQueueCallbackCount);
        this.callback = callback;
    }

    @Override
    public void onSuccess(ScQueueMsgMetadata metadata) {
        if (scQueueCallbackCount.decrementAndGet() <= 0) {
            callback.onSuccess(metadata);
        }
    }

    @Override
    public void onFailure(Throwable t) {
        callback.onFailure(new RuleEngineException(t.getMessage(), t));
    }
}
