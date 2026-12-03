// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.cache.edge;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("RelatedEdgeIdsCache")
public class RelatedEdgesCaffeineCache extends CaffeineScTransactionalCache<RelatedEdgesCacheKey, RelatedEdgesCacheValue> {

    public RelatedEdgesCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.RELATED_EDGES_CACHE);
    }

}
