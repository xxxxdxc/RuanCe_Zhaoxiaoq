// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.ai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;
import com.sconnect.server.cache.CacheSpecsMap;
import com.sconnect.server.cache.TBRedisCacheConfiguration;
import com.sconnect.server.cache.ScJsonRedisSerializer;
import com.sconnect.server.cache.VersionedRedisScCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.ai.AiModel;

@Component("AiModelCache")
@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "redis")
class AiModelRedisCache extends VersionedRedisScCache<AiModelCacheKey, AiModel> {

    AiModelRedisCache(TBRedisCacheConfiguration configuration, CacheSpecsMap cacheSpecsMap, RedisConnectionFactory connectionFactory) {
        super(CacheConstants.AI_MODEL_CACHE, cacheSpecsMap, connectionFactory, configuration, new ScJsonRedisSerializer<>(AiModel.class));
    }

}
