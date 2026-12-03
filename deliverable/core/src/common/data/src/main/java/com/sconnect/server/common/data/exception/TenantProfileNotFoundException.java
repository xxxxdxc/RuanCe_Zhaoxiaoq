// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.exception;

import lombok.Getter;
import com.sconnect.server.common.data.id.TenantId;

public class TenantProfileNotFoundException extends RuntimeException {

    @Getter
    private final TenantId tenantId;

    public TenantProfileNotFoundException(TenantId tenantId) {
        super("Profile for tenant with id " + tenantId + " not found");
        this.tenantId = tenantId;
    }

}
