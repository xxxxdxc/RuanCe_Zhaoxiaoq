// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.alarm;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.id.TenantId;

@Data
@RequiredArgsConstructor
class AlarmTypesCacheEvictEvent {
    private final TenantId tenantId;
}
