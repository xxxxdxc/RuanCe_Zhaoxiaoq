// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.service;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.actors.AbstractScActor;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ProcessFailureStrategy;
import com.sconnect.server.common.msg.ScActorMsg;

@Slf4j
public abstract class ContextAwareActor extends AbstractScActor {

    public static final int ENTITY_PACK_LIMIT = 1024;

    protected final ActorSystemContext systemContext;

    public ContextAwareActor(ActorSystemContext systemContext) {
        super();
        this.systemContext = systemContext;
    }

    @Override
    public boolean process(ScActorMsg msg) {
        if (log.isDebugEnabled()) {
            log.debug("Processing msg: {}", msg);
        }
        if (!doProcess(msg)) {
            log.warn("Unprocessed message: {}!", msg);
        }
        return false;
    }

    protected abstract boolean doProcess(ScActorMsg msg);

    @Override
    public ProcessFailureStrategy onProcessFailure(ScActorMsg msg, Throwable t) {
        log.debug("[{}] Processing failure for msg {}", getActorRef().getActorId(), msg, t);
        return doProcessFailure(t);
    }

    protected ProcessFailureStrategy doProcessFailure(Throwable t) {
        if (t instanceof Error) {
            return ProcessFailureStrategy.stop();
        } else {
            return ProcessFailureStrategy.resume();
        }
    }
}
