// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.common;

import com.sconnect.server.common.msg.queue.RuleEngineException;
import com.sconnect.server.common.msg.queue.ScMsgCallback;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;

import java.util.concurrent.atomic.AtomicInteger;

public class MultipleScQueueScMsgCallbackWrapper implements ScQueueCallback {

    private final AtomicInteger scQueueCallbackCount;
    private final ScMsgCallback scMsgCallback;

    public MultipleScQueueScMsgCallbackWrapper(int scQueueCallbackCount, ScMsgCallback scMsgCallback) {
        this.scQueueCallbackCount = new AtomicInteger(scQueueCallbackCount);
        this.scMsgCallback = scMsgCallback;
    }

    @Override
    public void onSuccess(ScQueueMsgMetadata metadata) {
        if (scQueueCallbackCount.decrementAndGet() <= 0) {
            scMsgCallback.onSuccess();
        }
    }

    @Override
    public void onFailure(Throwable t) {
        scMsgCallback.onFailure(new RuleEngineException(t.getMessage(), t));
    }
}
