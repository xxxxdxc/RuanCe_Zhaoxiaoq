// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.agent;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.id.AgentId;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("AgentSessionCache")
public class AgentSessionCaffeineCache extends CaffeineScTransactionalCache<AgentId, String> {

    public AgentSessionCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.AGENT_SESSIONS_CACHE);
    }

}
