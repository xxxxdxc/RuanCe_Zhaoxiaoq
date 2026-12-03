// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.queue.discovery.TenantRoutingInfo;
import com.sconnect.server.queue.discovery.TenantRoutingInfoService;
import com.sconnect.server.service.cache.IntegrationExecutorTenantProfileCache;

@Slf4j
@Service
public class IntegrationTenantRoutingInfoService implements TenantRoutingInfoService {

    private final IntegrationExecutorTenantProfileCache tenantProfileCache;

    public IntegrationTenantRoutingInfoService(@Lazy IntegrationExecutorTenantProfileCache tenantProfileCache) {
        this.tenantProfileCache = tenantProfileCache;
    }

    @Override
    public TenantRoutingInfo getRoutingInfo(TenantId tenantId) {
        TenantProfile profile = tenantProfileCache.get(tenantId);
        if (profile == null) {
            log.warn("Tenant profile not found for tenant [{}], using default routing info", tenantId);
            return new TenantRoutingInfo(tenantId, null, false);
        }
        return new TenantRoutingInfo(tenantId, profile.getId(), profile.isIsolatedScRuleEngine());
    }

}
