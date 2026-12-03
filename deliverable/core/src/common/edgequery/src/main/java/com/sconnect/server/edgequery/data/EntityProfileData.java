// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data;

import lombok.ToString;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edgequery.fields.EntityFields;

import java.util.UUID;

@ToString(callSuper = true)
public class EntityProfileData extends BaseEntityData<EntityFields> {

    private final EntityType entityType;

    public EntityProfileData(UUID entityId, EntityType entityType) {
        super(entityId);
        this.entityType = entityType;
    }

    @Override
    public EntityType getEntityType() {
        return entityType;
    }

}
