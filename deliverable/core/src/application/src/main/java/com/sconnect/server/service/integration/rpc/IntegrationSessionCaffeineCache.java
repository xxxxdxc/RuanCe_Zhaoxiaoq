// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration.rpc;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.id.IntegrationId;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("RemoteIntegrationCache")
public class IntegrationSessionCaffeineCache extends CaffeineScTransactionalCache<IntegrationId, IntegrationSession> {

    public IntegrationSessionCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.REMOTE_INTEGRATIONS_CACHE);
    }

}
