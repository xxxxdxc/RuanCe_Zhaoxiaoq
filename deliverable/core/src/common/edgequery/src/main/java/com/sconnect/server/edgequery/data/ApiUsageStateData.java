// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data;

import lombok.ToString;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edgequery.fields.ApiUsageStateFields;

import java.util.UUID;

@ToString(callSuper = true)
public class ApiUsageStateData extends BaseEntityData<ApiUsageStateFields> {

    public ApiUsageStateData(UUID entityId) {
        super(entityId);
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.API_USAGE_STATE;
    }

    @Override
    public String getEntityName() {
        return getOwnerName();
    }

    @Override
    public String getOwnerName() {
        return repo.getOwnerEntityName(fields.getEntityId());
    }

}
