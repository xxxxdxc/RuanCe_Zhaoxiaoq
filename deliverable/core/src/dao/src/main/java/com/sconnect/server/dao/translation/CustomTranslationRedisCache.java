// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.translation;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CacheSpecsMap;
import com.sconnect.server.cache.RedisScTransactionalCache;
import com.sconnect.server.cache.TBRedisCacheConfiguration;
import com.sconnect.server.cache.ScJsonRedisSerializer;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.translation.CustomTranslation;
import com.sconnect.server.dao.model.sql.CustomTranslationCompositeKey;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "redis")
@Service("CustomTranslationCache")
public class CustomTranslationRedisCache extends RedisScTransactionalCache<CustomTranslationCompositeKey, CustomTranslation> {

    public CustomTranslationRedisCache(TBRedisCacheConfiguration configuration, CacheSpecsMap cacheSpecsMap, RedisConnectionFactory connectionFactory) {
        super(CacheConstants.CUSTOM_TRANSLATION_CACHE, cacheSpecsMap, connectionFactory, configuration,  new ScJsonRedisSerializer<>(CustomTranslation.class));
    }

}
