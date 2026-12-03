// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.integration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.VersionedCaffeineScCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.integration.Integration;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("IntegrationCache")
public class IntegrationCaffeineCache extends VersionedCaffeineScCache<IntegrationCacheKey, Integration> {

    public IntegrationCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.INTEGRATIONS_CACHE);
    }

}
