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
import com.sconnect.server.common.data.agent.Agent;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "redis")
@Service("AgentCache")
public class AgentRedisCache extends RedisScTransactionalCache<AgentCacheKey, Agent> {

    public AgentRedisCache(TBRedisCacheConfiguration configuration, CacheSpecsMap cacheSpecsMap, RedisConnectionFactory connectionFactory) {
        super(CacheConstants.AGENT_CACHE, cacheSpecsMap, connectionFactory, configuration, new ScJsonRedisSerializer<>(Agent.class));
    }
}
