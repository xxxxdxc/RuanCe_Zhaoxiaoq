// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.query;

import lombok.Data;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.relation.EntitySearchDirection;

@Data
public abstract class EntitySearchQueryFilter implements EntityFilter {

    private AliasEntityId rootEntity;
    private String relationType;
    private EntitySearchDirection direction;
    private int maxLevel;
    private boolean fetchLastLevelOnly;
    private boolean rootStateEntity;
    private AliasEntityId defaultStateEntity;

}
