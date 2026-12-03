// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.query;

import lombok.Data;
import com.sconnect.server.common.data.EntityType;

@Data
public class EntityGroupNameFilter implements EntityFilter {
    @Override
    public EntityFilterType getType() {
        return EntityFilterType.ENTITY_GROUP_NAME;
    }

    private EntityType groupType;

    private String entityGroupNameFilter;

}
