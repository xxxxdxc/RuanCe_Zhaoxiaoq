// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.entity;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.TenantId;

@Data
@RequiredArgsConstructor
class EntityCountCacheEvictEvent {
    private final TenantId tenantId;
    private final EntityType entityType;
}
