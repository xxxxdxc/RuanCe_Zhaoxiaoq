// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.user;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.permission.MergedUserPermissions;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("PermissionCache")
public class UserPermissionCaffeineCache extends CaffeineScTransactionalCache<UserPermissionCacheKey, MergedUserPermissions> {

    public UserPermissionCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.USER_PERMISSIONS_CACHE);
    }

}
