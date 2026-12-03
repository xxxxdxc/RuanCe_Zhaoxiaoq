// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.wl;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.wl.WhiteLabeling;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("WhiteLabelingCache")
public class WhiteLabelingCaffeineCache extends CaffeineScTransactionalCache<WhiteLabelingCacheKey, WhiteLabeling> {

    public WhiteLabelingCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.WHITE_LABELING_CACHE);
    }

}
