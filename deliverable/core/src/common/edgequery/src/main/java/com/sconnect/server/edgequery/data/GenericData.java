// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data;

import lombok.ToString;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edgequery.fields.EntityFields;

import java.util.UUID;

@ToString(callSuper = true)
public class GenericData extends BaseEntityData<EntityFields> {

    private final EntityType entityType;

    public GenericData(EntityType entityType, UUID entityId) {
        super(entityId);
        this.entityType = entityType;
    }

    @Override
    public EntityType getEntityType() {
        return entityType;
    }
}
