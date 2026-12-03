// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.cache.secret;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.secret.Secret;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("SecretCache")
public class SecretCaffeineCache extends CaffeineScTransactionalCache<SecretCacheKey, Secret> {

    public SecretCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.SECRETS_CACHE);
    }

}
