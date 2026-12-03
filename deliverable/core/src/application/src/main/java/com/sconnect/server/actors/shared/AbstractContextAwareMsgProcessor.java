// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.shared;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ScActorCtx;
import com.sconnect.server.common.msg.ScActorMsg;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;

@Slf4j
public abstract class AbstractContextAwareMsgProcessor {

    protected final ActorSystemContext systemContext;

    protected AbstractContextAwareMsgProcessor(ActorSystemContext systemContext) {
        super();
        this.systemContext = systemContext;
    }

    private ScheduledExecutorService getScheduler() {
        return systemContext.getScheduler();
    }

    protected ScheduledFuture<?> schedulePeriodicMsgWithDelay(ScActorCtx ctx, ScActorMsg msg, long delayInMs, long periodInMs) {
        return systemContext.schedulePeriodicMsgWithDelay(ctx, msg, delayInMs, periodInMs);
    }

    protected void scheduleMsgWithDelay(ScActorCtx ctx, ScActorMsg msg, long delayInMs) {
        systemContext.scheduleMsgWithDelay(ctx, msg, delayInMs);
    }

}
