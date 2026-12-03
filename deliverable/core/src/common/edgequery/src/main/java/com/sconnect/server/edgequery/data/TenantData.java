// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edgequery.fields.TenantFields;

import java.util.UUID;

public class TenantData extends BaseEntityData<TenantFields> {

    public TenantData(UUID entityId) {
        super(entityId);
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.TENANT;
    }

}
