// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.cache;

import com.sconnect.server.cache.limits.TenantProfileProvider;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.TenantProfileId;

public interface IntegrationExecutorTenantProfileCache extends TenantProfileProvider {

    TenantProfile get(TenantId tenantId);

    void evict(TenantProfileId profileId);

    void evict(TenantId tenantId);

}
