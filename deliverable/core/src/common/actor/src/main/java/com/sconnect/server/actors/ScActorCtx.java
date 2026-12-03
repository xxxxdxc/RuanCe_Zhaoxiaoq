// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.actors;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.msg.ScActorMsg;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

public interface ScActorCtx extends ScActorRef {

    ScActorId getSelf();

    ScActorRef getParentRef();

    void tell(ScActorId target, ScActorMsg msg);

    void stop(ScActorId target);

    ScActorRef getOrCreateChildActor(ScActorId actorId, Supplier<String> dispatcher, Supplier<ScActorCreator> creator, Supplier<Boolean> createCondition);

    void broadcastToChildren(ScActorMsg msg);

    void broadcastToChildren(ScActorMsg msg, boolean highPriority);

    void broadcastToChildrenByType(ScActorMsg msg, EntityType entityType);

    void broadcastToChildren(ScActorMsg msg, Predicate<ScActorId> childFilter);

    void broadcastToChildren(ScActorMsg msg, Predicate<ScActorId> childFilter, boolean highPriority);

    List<ScActorId> filterChildren(Predicate<ScActorId> childFilter);
}
