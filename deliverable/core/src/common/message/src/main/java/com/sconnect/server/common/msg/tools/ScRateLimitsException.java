// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.msg.tools;

import lombok.Getter;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.exception.AbstractRateLimitException;

/**
 * Created by ashvayka on 22.10.18.
 */
public class ScRateLimitsException extends AbstractRateLimitException {
    @Getter
    private final EntityType entityType;

    public ScRateLimitsException(EntityType entityType) {
        super(entityType.name() + " rate limits reached!");
        this.entityType = entityType;
    }

    public ScRateLimitsException(EntityType entityType, String msg) {
        super(msg);
        this.entityType = entityType;
    }

    public ScRateLimitsException(String message) {
        super(message);
        this.entityType = null;
    }

}
