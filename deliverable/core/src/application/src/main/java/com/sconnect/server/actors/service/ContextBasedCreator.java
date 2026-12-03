// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.service;

import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ScActorCreator;

public abstract class ContextBasedCreator implements ScActorCreator {

    protected final transient ActorSystemContext context;

    public ContextBasedCreator(ActorSystemContext context) {
        super();
        this.context = context;
    }
}
