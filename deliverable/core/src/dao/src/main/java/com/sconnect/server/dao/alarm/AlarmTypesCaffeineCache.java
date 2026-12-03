// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.alarm;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.EntitySubtype;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("AlarmTypesCache")
public class AlarmTypesCaffeineCache extends CaffeineScTransactionalCache<TenantId, PageData<EntitySubtype>> {

    public AlarmTypesCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.ALARM_TYPES_CACHE);
    }

}
