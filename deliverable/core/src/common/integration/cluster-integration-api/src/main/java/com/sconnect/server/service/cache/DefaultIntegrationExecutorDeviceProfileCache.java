// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.cache;

import com.google.common.util.concurrent.ListenableFuture;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.DeviceProfileCacheInfo;
import com.sconnect.server.queue.util.ScIntegrationExecutorComponent;
import com.sconnect.server.service.data.EntityCacheKey;
import com.sconnect.server.service.integration.IntegrationConfigurationService;

@Slf4j
@Service
@RequiredArgsConstructor
@ScIntegrationExecutorComponent
public class DefaultIntegrationExecutorDeviceProfileCache extends AbstractIntegrationExecutorCache<DeviceProfileCacheInfo> implements IntegrationExecutorDeviceProfileCache {

    private final IntegrationConfigurationService integrationConfigurationService;

    @Override
    protected ListenableFuture<DeviceProfileCacheInfo> fetchProfile(EntityCacheKey key) {
        return integrationConfigurationService.getDeviceProfile(key.tenantId(), key.name());
    }

    @Override
    protected boolean isProfileCache() {
        return true;
    }

}
