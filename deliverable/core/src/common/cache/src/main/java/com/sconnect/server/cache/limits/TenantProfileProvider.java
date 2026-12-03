// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.cache.limits;

import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.id.TenantId;

public interface TenantProfileProvider {

    TenantProfile get(TenantId tenantId);

}
