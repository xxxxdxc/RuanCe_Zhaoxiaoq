// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.ScActorStopReason;

@Slf4j
public class TestRootActor extends AbstractScActor {

    @Getter
    private final ScActorId actorId;
    @Getter
    private final ActorTestCtx testCtx;

    private boolean initialized;
    private long sum;
    private int count;

    public TestRootActor(ScActorId actorId, ActorTestCtx testCtx) {
        this.actorId = actorId;
        this.testCtx = testCtx;
    }

    @Override
    public void init(ScActorCtx ctx) throws ScActorException {
        super.init(ctx);
        initialized = true;
    }

    @Override
    public boolean process(ScActorMsg msg) {
        if (initialized) {
            int value = ((IntScActorMsg) msg).getValue();
            sum += value;
            count += 1;
            if (count == testCtx.getExpectedInvocationCount()) {
                testCtx.getActual().set(sum);
                testCtx.getInvocationCount().addAndGet(count);
                sum = 0;
                count = 0;
                testCtx.getLatch().countDown();
            }
        }
        return true;
    }

    @Override
    public void destroy(ScActorStopReason stopReason, Throwable cause) {

    }

    public static class TestRootActorCreator implements ScActorCreator {

        private final ScActorId actorId;
        private final ActorTestCtx testCtx;

        public TestRootActorCreator(ScActorId actorId, ActorTestCtx testCtx) {
            this.actorId = actorId;
            this.testCtx = testCtx;
        }

        @Override
        public ScActorId createActorId() {
            return actorId;
        }

        @Override
        public ScActor createActor() {
            return new TestRootActor(actorId, testCtx);
        }
    }
}
