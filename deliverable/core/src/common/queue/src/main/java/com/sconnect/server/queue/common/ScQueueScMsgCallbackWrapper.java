// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.common;

import com.sconnect.server.common.msg.queue.RuleEngineException;
import com.sconnect.server.common.msg.queue.ScMsgCallback;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;

public class ScQueueScMsgCallbackWrapper implements ScQueueCallback {

    private final ScMsgCallback scMsgCallback;

    public ScQueueScMsgCallbackWrapper(ScMsgCallback scMsgCallback) {
        this.scMsgCallback = scMsgCallback;
    }

    @Override
    public void onSuccess(ScQueueMsgMetadata metadata) {
        scMsgCallback.onSuccess();
    }

    @Override
    public void onFailure(Throwable t) {
        scMsgCallback.onFailure(new RuleEngineException(t.getMessage(), t));
    }
}
