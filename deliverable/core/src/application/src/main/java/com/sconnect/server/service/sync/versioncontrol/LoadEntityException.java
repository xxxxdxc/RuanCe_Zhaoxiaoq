// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync.versioncontrol;

import lombok.Getter;
import com.sconnect.server.common.data.id.EntityId;

@SuppressWarnings("rawtypes")
public class LoadEntityException extends RuntimeException {

    private static final long serialVersionUID = -1749719992370409504L;
    @Getter
    private final EntityId externalId;

    public LoadEntityException(EntityId externalId, Throwable cause) {
        super(cause);
        this.externalId = externalId;
    }
}
