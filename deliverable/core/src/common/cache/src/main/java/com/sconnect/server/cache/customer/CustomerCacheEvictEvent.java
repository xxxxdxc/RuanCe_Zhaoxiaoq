// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.cache.customer;

import com.sconnect.server.common.data.id.TenantId;

public record CustomerCacheEvictEvent(TenantId tenantId, String newTitle, String oldTitle) {
}
