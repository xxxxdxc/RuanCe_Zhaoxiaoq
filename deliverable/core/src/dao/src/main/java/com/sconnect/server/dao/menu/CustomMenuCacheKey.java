// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.menu;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.HasTenantId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CustomMenuCacheKey implements HasTenantId {

    private TenantId tenantId;
    private CustomerId customerId;
    private UserId userId;

    public static CustomMenuCacheKey forUser(TenantId tenantId, CustomerId customerId, UserId userId) {
        return new CustomMenuCacheKey(tenantId, customerId, userId);
    }

    public static CustomMenuCacheKey forTenant(TenantId tenantId) {
        return new CustomMenuCacheKey(tenantId, null, null);
    }

}
