// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.group;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CacheSpecsMap;
import com.sconnect.server.cache.RedisScTransactionalCache;
import com.sconnect.server.cache.TBRedisCacheConfiguration;
import com.sconnect.server.cache.ScJsonRedisSerializer;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.group.EntityGroup;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "redis")
@Service("EntityGroupCache")
public class EntityGroupRedisCache extends RedisScTransactionalCache<EntityGroupCacheKey, EntityGroup> {

    public EntityGroupRedisCache(CacheSpecsMap cacheSpecsMap, RedisConnectionFactory connectionFactory, TBRedisCacheConfiguration configuration) {
        super(CacheConstants.ENTITY_GROUP_CACHE, cacheSpecsMap, connectionFactory, configuration, new ScJsonRedisSerializer<>(EntityGroup.class));
    }

}
