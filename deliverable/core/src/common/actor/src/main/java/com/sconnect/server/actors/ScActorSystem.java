// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.actors;

import com.sconnect.server.common.msg.ScActorMsg;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Predicate;

public interface ScActorSystem {

    ScheduledExecutorService getScheduler();

    void createDispatcher(String dispatcherId, ExecutorService executor);

    void destroyDispatcher(String dispatcherId);

    ScActorRef getActor(ScActorId actorId);

    ScActorRef createRootActor(String dispatcherId, ScActorCreator creator);

    ScActorRef createChildActor(String dispatcherId, ScActorCreator creator, ScActorId parent);

    void tell(ScActorId target, ScActorMsg actorMsg);

    void tellWithHighPriority(ScActorId target, ScActorMsg actorMsg);

    void stop(ScActorRef actorRef);

    void stop(ScActorId actorId);

    void stop();

    void broadcastToChildren(ScActorId parent, ScActorMsg msg);

    void broadcastToChildren(ScActorId parent, ScActorMsg msg, boolean highPriority);

    void broadcastToChildren(ScActorId parent, Predicate<ScActorId> childFilter, ScActorMsg msg);

    void broadcastToChildren(ScActorId parent, Predicate<ScActorId> childFilter, ScActorMsg msg, boolean highPriority);

    List<ScActorId> filterChildren(ScActorId parent, Predicate<ScActorId> childFilter);
}
