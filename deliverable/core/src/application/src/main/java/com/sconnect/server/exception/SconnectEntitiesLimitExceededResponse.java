// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.exception;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.exception.SconnectErrorCode;

@Schema
public class SconnectEntitiesLimitExceededResponse extends SconnectErrorResponse {

    private final EntityType entityType;

    private final Long limit;

    protected SconnectEntitiesLimitExceededResponse(String message, EntityType entityType, Long limit) {
        super(message, SconnectErrorCode.ENTITIES_LIMIT_EXCEEDED, HttpStatus.FORBIDDEN);
        this.entityType = entityType;
        this.limit = limit;
    }

    public static SconnectEntitiesLimitExceededResponse of(final String message, final EntityType entityType, final Long limit) {
        return new SconnectEntitiesLimitExceededResponse(message, entityType, limit);
    }

    @Schema(description = "Entity type", accessMode = Schema.AccessMode.READ_ONLY)
    public EntityType getEntityType() {
        return entityType;
    }

    @Schema(description = "Limit", accessMode = Schema.AccessMode.READ_ONLY)
    public Long getLimit() {
        return limit;
    }

}
