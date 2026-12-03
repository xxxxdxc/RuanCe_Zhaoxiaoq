// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.wl;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CacheSpecsMap;
import com.sconnect.server.cache.RedisScTransactionalCache;
import com.sconnect.server.cache.TBRedisCacheConfiguration;
import com.sconnect.server.cache.ScJsonRedisSerializer;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.wl.WhiteLabeling;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "redis")
@Service("WhiteLabelingCache")
public class WhiteLabelingRedisCache extends RedisScTransactionalCache<WhiteLabelingCacheKey, WhiteLabeling> {

    public WhiteLabelingRedisCache(TBRedisCacheConfiguration configuration, CacheSpecsMap cacheSpecsMap, RedisConnectionFactory connectionFactory) {
        super(CacheConstants.WHITE_LABELING_CACHE, cacheSpecsMap, connectionFactory, configuration, new ScJsonRedisSerializer<>(WhiteLabeling.class));
    }
}
