// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.role;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.VersionedCaffeineScCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.role.Role;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("RoleCache")
public class RoleCaffeineCache extends VersionedCaffeineScCache<RoleCacheKey, Role> {

    public RoleCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.ROLE_CACHE);
    }

}
