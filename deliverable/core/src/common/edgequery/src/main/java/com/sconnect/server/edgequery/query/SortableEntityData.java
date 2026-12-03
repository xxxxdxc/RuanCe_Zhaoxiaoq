// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.edgequery.query;

import lombok.Data;
import com.sconnect.server.common.data.edgequery.DataPoint;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.edgequery.data.EntityData;

import java.util.UUID;

@Data
public class SortableEntityData {

    private final EntityData entityData;
    private DataPoint sortValue;
    private boolean readAttrs;
    private boolean readTs;

    public UUID getId(){
        return entityData.getId();
    }

    public EntityId getEntityId() {
        return EntityIdFactory.getByTypeAndUuid(entityData.getEntityType(), entityData.getId());
    }
}
