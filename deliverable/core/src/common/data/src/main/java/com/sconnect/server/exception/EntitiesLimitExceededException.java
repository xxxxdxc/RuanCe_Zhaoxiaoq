// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.exception;

import lombok.Getter;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.TenantId;

public class EntitiesLimitExceededException extends DataValidationException {

    @Getter
    private final TenantId tenantId;
    @Getter
    private final EntityType entityType;

    @Getter
    private final long limit;

    public EntitiesLimitExceededException(TenantId tenantId, EntityType entityType, long limit) {
        super(entityType.getNormalName() + "s limit reached");
        this.tenantId = tenantId;
        this.entityType = entityType;
        this.limit = limit;
    }

}
