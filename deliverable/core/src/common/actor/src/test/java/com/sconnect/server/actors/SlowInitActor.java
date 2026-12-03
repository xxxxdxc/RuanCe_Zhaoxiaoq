// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class SlowInitActor extends TestRootActor {

    public SlowInitActor(ScActorId actorId, ActorTestCtx testCtx) {
        super(actorId, testCtx);
    }

    @Override
    public void init(ScActorCtx ctx) throws ScActorException {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        super.init(ctx);
    }

    public static class SlowInitActorCreator implements ScActorCreator {

        private final ScActorId actorId;
        private final ActorTestCtx testCtx;

        public SlowInitActorCreator(ScActorId actorId, ActorTestCtx testCtx) {
            this.actorId = actorId;
            this.testCtx = testCtx;
        }

        @Override
        public ScActorId createActorId() {
            return actorId;
        }

        @Override
        public ScActor createActor() {
            return new SlowInitActor(actorId, testCtx);
        }
    }
}
