// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.EntityId;

import java.util.function.Predicate;

@RequiredArgsConstructor
public class ScEntityTypeActorIdPredicate implements Predicate<ScActorId> {

    private final EntityType entityType;

    @Override
    public boolean test(ScActorId actorId) {
        return actorId instanceof ScEntityActorId && testEntityId(((ScEntityActorId) actorId).getEntityId());
    }

    protected boolean testEntityId(EntityId entityId) {
        return entityId.getEntityType().equals(entityType);
    }
}
