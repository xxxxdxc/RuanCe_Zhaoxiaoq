// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.edge;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.id.EdgeId;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("EdgeSessionCache")
public class EdgeSessionCaffeineCache extends CaffeineScTransactionalCache<EdgeId, String> {

    public EdgeSessionCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.EDGE_SESSIONS_CACHE);
    }

}
