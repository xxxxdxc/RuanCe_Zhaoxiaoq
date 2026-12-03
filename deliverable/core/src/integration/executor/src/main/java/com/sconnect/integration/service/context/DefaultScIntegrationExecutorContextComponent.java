// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service.context;

import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.integration.api.IntegrationRateLimitService;
import com.sconnect.integration.api.IntegrationStatisticsService;
import com.sconnect.server.cache.ScCacheValueWrapper;
import com.sconnect.server.cache.VersionedScCache;
import com.sconnect.server.cache.device.DeviceCacheKey;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.service.integration.downlink.DownlinkCacheService;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
@Data
@RequiredArgsConstructor
public class DefaultScIntegrationExecutorContextComponent implements ScIntegrationExecutorContextComponent {

    private final DownlinkCacheService downlinkCacheService;
    private final VersionedScCache<DeviceCacheKey, Device> deviceCache;
    private final IntegrationStatisticsService integrationStatisticsService;
    private final IntegrationRateLimitService rateLimitService;
    private EventLoopGroup eventLoopGroup;
    private ScheduledExecutorService scheduledExecutorService;
    private ExecutorService generalExecutorService;
    private ExecutorService callBackExecutorService;

    @PostConstruct
    public void init() {
        eventLoopGroup = new NioEventLoopGroup();
        scheduledExecutorService = SconnectExecutors.newScheduledThreadPool(3, "integration-scheduled");
        generalExecutorService = SconnectExecutors.newWorkStealingPool(20, "integration-general");
        callBackExecutorService = SconnectExecutors.newWorkStealingPool(Math.max(2, Runtime.getRuntime().availableProcessors()), "integration-callback");
    }

    @PreDestroy
    public void destroy() {
        eventLoopGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS);
        if (scheduledExecutorService != null) {
            scheduledExecutorService.shutdownNow();
        }
        if (generalExecutorService != null) {
            generalExecutorService.shutdownNow();
        }
        if (callBackExecutorService != null) {
            callBackExecutorService.shutdownNow();
        }
    }

    @Override
    public Device findCachedDeviceByTenantIdAndName(TenantId tenantId, String deviceName) {
        ScCacheValueWrapper<Device> cacheValue = deviceCache.get(new DeviceCacheKey(tenantId, deviceName));
        return cacheValue == null ? null : cacheValue.get();
    }

}
