// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration.rpc;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CacheSpecsMap;
import com.sconnect.server.cache.RedisScTransactionalCache;
import com.sconnect.server.cache.TBRedisCacheConfiguration;
import com.sconnect.server.cache.ScJsonRedisSerializer;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.id.IntegrationId;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "redis")
@Service("RemoteIntegrationCache")
public class IntegrationSessionRedisCache extends RedisScTransactionalCache<IntegrationId, IntegrationSession> {

    public IntegrationSessionRedisCache(TBRedisCacheConfiguration configuration, CacheSpecsMap cacheSpecsMap, RedisConnectionFactory connectionFactory) {
        super(CacheConstants.REMOTE_INTEGRATIONS_CACHE, cacheSpecsMap, connectionFactory, configuration, new ScJsonRedisSerializer<>(IntegrationSession.class));
    }
}
