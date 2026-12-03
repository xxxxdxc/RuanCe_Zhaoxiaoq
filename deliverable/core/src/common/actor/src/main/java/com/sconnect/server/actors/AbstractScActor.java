// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

import lombok.Getter;

public abstract class AbstractScActor implements ScActor {

    @Getter
    protected ScActorCtx ctx;

    @Override
    public void init(ScActorCtx ctx) throws ScActorException {
        this.ctx = ctx;
    }

    @Override
    public ScActorRef getActorRef() {
        return ctx;
    }
}
