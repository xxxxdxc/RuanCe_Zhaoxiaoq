// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

import lombok.Getter;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.EntityId;

import java.util.Objects;

public class ScCalculatedFieldEntityActorId implements ScActorId {

    @Getter
    private final EntityId entityId;

    public ScCalculatedFieldEntityActorId(EntityId entityId) {
        this.entityId = entityId;
    }

    @Override
    public String toString() {
        return entityId.getEntityType() + "|" + entityId.getId();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ScCalculatedFieldEntityActorId that = (ScCalculatedFieldEntityActorId) o;
        return entityId.equals(that.entityId);
    }

    @Override
    public int hashCode() {
        // Magic number to ensure that the hash does not match with the hash of other actor id - (ScEntityActorId)
        return 42 + Objects.hash(entityId);
    }

    @Override
    public EntityType getEntityType() {
        return entityId.getEntityType();
    }
}
