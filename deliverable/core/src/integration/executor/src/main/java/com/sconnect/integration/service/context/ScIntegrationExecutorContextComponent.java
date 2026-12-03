// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service.context;

import io.netty.channel.EventLoopGroup;
import com.sconnect.integration.api.IntegrationRateLimitService;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.service.integration.downlink.DownlinkCacheService;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;

public interface ScIntegrationExecutorContextComponent {

    /*
        We assume that the device is already cached during processing of the uplink.
     */
    Device findCachedDeviceByTenantIdAndName(TenantId tenantId, String deviceName);

    DownlinkCacheService getDownlinkCacheService();

    EventLoopGroup getEventLoopGroup();

    ScheduledExecutorService getScheduledExecutorService();

    ExecutorService getCallBackExecutorService();

    ExecutorService getGeneralExecutorService();

    IntegrationRateLimitService getRateLimitService();
}
