// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.integration.api.IntegrationRateLimitService;
import com.sconnect.integration.api.IntegrationStatisticsService;
import com.sconnect.integration.api.util.LogSettingsComponent;
import com.sconnect.server.dao.asset.AssetService;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.converter.ConverterService;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.dao.device.DeviceService;
import com.sconnect.server.dao.entityview.EntityViewService;
import com.sconnect.server.dao.event.EventService;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.integration.IntegrationService;
import com.sconnect.server.dao.relation.RelationService;
import com.sconnect.server.dao.secret.SecretConfigurationService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.integration.downlink.DownlinkCacheService;
import com.sconnect.server.service.state.DeviceStateService;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@ScCoreComponent
@Component
@Data
public class IntegrationContextComponent {

    private volatile boolean isClosed = false;

    @EventListener
    public void handleContextClosed(ContextClosedEvent event) {
        isClosed = true;
    }

    @Autowired
    private ScServiceInfoProvider serviceInfoProvider;

    @Autowired
    private DeviceStateService deviceStateService;

    @Lazy
    @Autowired
    private PlatformIntegrationService platformIntegrationService;

    @Lazy
    @Autowired
    private IntegrationService integrationService;

    @Lazy
    @Autowired
    private ConverterService converterService;

    @Lazy
    @Autowired
    private DeviceService deviceService;

    @Lazy
    @Autowired
    private EntityViewService entityViewService;

    @Lazy
    @Autowired
    private RelationService relationService;

    @Lazy
    @Autowired
    private AttributesService attributesService;

    @Lazy
    @Autowired
    private TelemetrySubscriptionService telemetrySubscriptionService;

    @Lazy
    @Autowired
    private EventService eventService;

    @Lazy
    @Autowired
    private DownlinkCacheService downlinkCacheService;

    @Lazy
    @Autowired
    private ConverterContextComponent converterContextComponent;

    @Lazy
    @Autowired
    private CustomerService customerService;

    @Lazy
    @Autowired
    private AssetService assetService;

    @Lazy
    @Autowired
    private EntityGroupService entityGroupService;

    @Lazy
    @Autowired
    private LogSettingsComponent logSettingsComponent;

    @Lazy
    @Autowired
    private IntegrationStatisticsService integrationStatisticsService;

    @Autowired
    private IntegrationRateLimitService rateLimitService;

    @Autowired
    private SecretConfigurationService secretConfigurationService;

    @Lazy
    @Autowired
    private EventStorageService eventStorageService;

    private EventLoopGroup eventLoopGroup;
    private ScheduledExecutorService scheduledExecutorService;
    private ExecutorService callBackExecutorService;
    private ExecutorService generalExecutorService;

    @PostConstruct
    public void init() {
        eventLoopGroup = new NioEventLoopGroup();
        scheduledExecutorService = SconnectExecutors.newScheduledThreadPool(3, "integration-scheduled");
        callBackExecutorService = SconnectExecutors.newWorkStealingPool(Math.max(2, Runtime.getRuntime().availableProcessors()), "integration-callback");
        generalExecutorService = SconnectExecutors.newWorkStealingPool(20, "integration-general");
    }

    @PreDestroy
    public void destroy() {
        eventLoopGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS);
        if (scheduledExecutorService != null) {
            scheduledExecutorService.shutdownNow();
        }
        if (callBackExecutorService != null) {
            callBackExecutorService.shutdownNow();
        }
        if (generalExecutorService != null) {
            generalExecutorService.shutdownNow();
        }
    }

    ScheduledExecutorService getScheduledExecutorService() {
        return scheduledExecutorService;
    }

    ExecutorService getCallBackExecutorService() {
        return callBackExecutorService;
    }

    ExecutorService getGeneralExecutorService() {
        return generalExecutorService;
    }

    public boolean isExceptionStackTraceEnabled() {
        return logSettingsComponent.isExceptionStackTraceEnabled();
    }
}
