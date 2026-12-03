// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.cache.agent;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.agent.AgentAppUnit;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("AgentAppUnitCache")
public class AgentAppUnitCaffeineCache extends CaffeineScTransactionalCache<AgentAppUnitCacheKey, AgentAppUnit> {

    public AgentAppUnitCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.AGENT_APP_UNIT_CACHE);
    }
}
