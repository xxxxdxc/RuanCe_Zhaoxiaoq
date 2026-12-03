// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.cache.agent;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.agent.AgentApplication;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("AgentApplicationCache")
public class AgentApplicationCaffeineCache extends CaffeineScTransactionalCache<AgentApplicationCacheKey, AgentApplication> {

    public AgentApplicationCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.AGENT_APPLICATION_CACHE);
    }
}
