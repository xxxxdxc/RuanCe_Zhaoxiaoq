// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.ScActorStopReason;

public interface ScActor {

    boolean process(ScActorMsg msg);

    ScActorRef getActorRef();

    default void init(ScActorCtx ctx) throws ScActorException {
    }

    default void destroy(ScActorStopReason stopReason, Throwable cause) throws ScActorException {
    }

    default InitFailureStrategy onInitFailure(int attempt, Throwable t) {
        return InitFailureStrategy.retryWithDelay(5000L * attempt);
    }

    default ProcessFailureStrategy onProcessFailure(ScActorMsg msg, Throwable t) {
        if (t instanceof Error) {
            return ProcessFailureStrategy.stop();
        } else {
            return ProcessFailureStrategy.resume();
        }
    }
}
