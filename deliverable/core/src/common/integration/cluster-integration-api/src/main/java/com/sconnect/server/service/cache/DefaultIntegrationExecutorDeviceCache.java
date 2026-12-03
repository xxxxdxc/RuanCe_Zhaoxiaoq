// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.cache;

import com.google.common.util.concurrent.ListenableFuture;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.DeviceCacheInfo;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.integration.IntegrationInfoProto;
import com.sconnect.server.queue.util.ScIntegrationExecutorComponent;
import com.sconnect.server.service.data.EntityUplinkData;
import com.sconnect.server.service.integration.IntegrationConfigurationService;

@Slf4j
@Service
@RequiredArgsConstructor
@ScIntegrationExecutorComponent
public class DefaultIntegrationExecutorDeviceCache extends AbstractIntegrationExecutorCache<DeviceCacheInfo> implements IntegrationExecutorDeviceCache {

    private final IntegrationConfigurationService integrationConfigurationService;

    @Override
    protected ListenableFuture<DeviceCacheInfo> fetchEntity(TenantId tenantId, IntegrationInfoProto proto, EntityUplinkData data) {
        return integrationConfigurationService.getDevice(tenantId, proto, data);
    }

}
