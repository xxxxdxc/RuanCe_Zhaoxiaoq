// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.cache.secret;

import com.sconnect.server.common.data.id.TenantId;

public record SecretCacheEvictEvent(TenantId tenantId, String name) {

}
