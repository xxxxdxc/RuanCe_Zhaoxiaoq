// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.cache.agent;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CacheSpecsMap;
import com.sconnect.server.cache.RedisScTransactionalCache;
import com.sconnect.server.cache.TBRedisCacheConfiguration;
import com.sconnect.server.cache.ScJsonRedisSerializer;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.agent.AgentProfile;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "redis")
@Service("AgentProfileCache")
public class AgentProfileRedisCache extends RedisScTransactionalCache<AgentProfileCacheKey, AgentProfile> {

    public AgentProfileRedisCache(TBRedisCacheConfiguration configuration, CacheSpecsMap cacheSpecsMap, RedisConnectionFactory connectionFactory) {
        super(CacheConstants.AGENT_PROFILE_CACHE, cacheSpecsMap, connectionFactory, configuration, new ScJsonRedisSerializer<>(AgentProfile.class));
    }
}
