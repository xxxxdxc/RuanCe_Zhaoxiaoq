// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.alarm;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.id.TenantId;

import java.util.HashSet;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("AlarmTypeNamesCache")
public class AlarmTypeNamesCaffeineCache extends CaffeineScTransactionalCache<TenantId, HashSet<String>> {

    public AlarmTypeNamesCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.ALARM_TYPE_NAMES_CACHE);
    }

}
