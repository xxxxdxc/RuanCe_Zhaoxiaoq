// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration.downlink;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.integration.api.data.DownLinkMsg;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("DownlinkCache")
public class DownlinkCaffeineCache extends CaffeineScTransactionalCache<DownlinkCacheKey, DownLinkMsg> {

    public DownlinkCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.DOWNLINK_CACHE);
    }

}
