// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.tenant;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.id.TenantId;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("TenantCache")
public class TenantCaffeineCache extends CaffeineScTransactionalCache<TenantId, Tenant> {

    public TenantCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.TENANTS_CACHE);
    }

}
