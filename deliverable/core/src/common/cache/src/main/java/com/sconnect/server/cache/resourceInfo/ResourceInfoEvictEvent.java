// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.cache.resourceInfo;

import lombok.Data;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;

@Data
public class ResourceInfoEvictEvent {
    private final TenantId tenantId;
    private final ScResourceId resourceId;
}
