// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.tenant;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CacheSpecsMap;
import com.sconnect.server.cache.RedisScTransactionalCache;
import com.sconnect.server.cache.TBRedisCacheConfiguration;
import com.sconnect.server.cache.ScJsonRedisSerializer;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.id.TenantId;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "redis")
@Service("TenantCache")
public class TenantRedisCache extends RedisScTransactionalCache<TenantId, Tenant> {

    public TenantRedisCache(TBRedisCacheConfiguration configuration, CacheSpecsMap cacheSpecsMap, RedisConnectionFactory connectionFactory) {
        super(CacheConstants.TENANTS_CACHE, cacheSpecsMap, connectionFactory, configuration, new ScJsonRedisSerializer<>(Tenant.class));
    }
}
