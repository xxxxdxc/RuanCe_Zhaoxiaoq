// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.data;

import lombok.Builder;
import org.jetbrains.annotations.NotNull;
import com.sconnect.server.common.data.id.TenantId;

@Builder
public record EntityCacheKey(TenantId tenantId, String name) {

    @NotNull
    @Override
    public String toString() {
        return tenantId + "_" + name;
    }

}
