// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.menu;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CacheSpecsMap;
import com.sconnect.server.cache.RedisScTransactionalCache;
import com.sconnect.server.cache.TBRedisCacheConfiguration;
import com.sconnect.server.cache.ScJsonRedisSerializer;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.id.CustomMenuId;
import com.sconnect.server.common.data.menu.CustomMenu;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "redis")
@Service("CustomMenuCache")
public class CustomMenuRedisCache extends RedisScTransactionalCache<CustomMenuId, CustomMenu> {

    public CustomMenuRedisCache(TBRedisCacheConfiguration configuration, CacheSpecsMap cacheSpecsMap, RedisConnectionFactory connectionFactory) {
        super(CacheConstants.CUSTOM_MENU_CACHE, cacheSpecsMap, connectionFactory, configuration, new ScJsonRedisSerializer<>(CustomMenu.class));
    }
}
