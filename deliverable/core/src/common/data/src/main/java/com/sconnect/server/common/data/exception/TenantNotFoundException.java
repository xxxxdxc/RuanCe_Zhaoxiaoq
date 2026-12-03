// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.exception;

import lombok.Getter;
import com.sconnect.server.common.data.id.TenantId;

public class TenantNotFoundException extends RuntimeException {

    @Getter
    private final TenantId tenantId;

    public TenantNotFoundException(TenantId tenantId) {
        super("Tenant with id " + tenantId + " not found");
        this.tenantId = tenantId;
    }

}
