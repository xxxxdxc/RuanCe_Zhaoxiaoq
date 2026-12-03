// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue.processing;

import jakarta.annotation.PostConstruct;
import org.springframework.context.ApplicationEventPublisher;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.dao.resource.ScResourceDataCache;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;
import com.sconnect.server.queue.util.AfterStartUp;
import com.sconnect.server.service.apiusage.ScApiUsageStateService;
import com.sconnect.server.service.profile.ScAssetProfileCache;
import com.sconnect.server.service.profile.ScDeviceProfileCache;
import com.sconnect.server.service.security.auth.jwt.settings.JwtSettingsService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public abstract class AbstractPartitionBasedConsumerService<N extends com.google.protobuf.GeneratedMessageV3> extends AbstractConsumerService<N> {

    private final Lock startupLock = new ReentrantLock();
    private volatile boolean started = false;
    private List<PartitionChangeEvent> pendingEvents = new ArrayList<>();

    public AbstractPartitionBasedConsumerService(ActorSystemContext actorContext,
                                                 ScTenantProfileCache tenantProfileCache,
                                                 ScDeviceProfileCache deviceProfileCache,
                                                 ScAssetProfileCache assetProfileCache,
                                                 ScResourceDataCache scResourceDataCache,
                                                 ScApiUsageStateService apiUsageStateService,
                                                 PartitionService partitionService,
                                                 ApplicationEventPublisher eventPublisher,
                                                 JwtSettingsService jwtSettingsService) {
        super(actorContext, tenantProfileCache, deviceProfileCache, assetProfileCache, scResourceDataCache, apiUsageStateService, partitionService, eventPublisher, jwtSettingsService);
    }

    @PostConstruct
    public void init() {
        super.init(getPrefix());
    }

    @AfterStartUp(order = AfterStartUp.REGULAR_SERVICE)
    @Override
    public void afterStartUp() {
        super.afterStartUp();
        onStartUp();
        startupLock.lock();
        try {
            for (PartitionChangeEvent partitionChangeEvent : pendingEvents) {
                log.info("Handling partition change event: {}", partitionChangeEvent);
                try {
                    onPartitionChangeEvent(partitionChangeEvent);
                } catch (Throwable t) {
                    log.error("Failed to handle partition change event: {}", partitionChangeEvent, t);
                }
            }
            started = true;
            pendingEvents = null;
        } finally {
            startupLock.unlock();
        }
    }

    @Override
    protected void onScApplicationEvent(PartitionChangeEvent event) {
        log.debug("Received partition change event: {}", event);
        if (!started) {
            startupLock.lock();
            try {
                if (!started) {
                    log.debug("App not started yet, storing event for later: {}", event);
                    pendingEvents.add(event);
                    return;
                }
            } finally {
                startupLock.unlock();
            }
        }
        log.info("Handling partition change event: {}", event);
        onPartitionChangeEvent(event);
    }

    protected abstract void onStartUp();

    protected abstract void onPartitionChangeEvent(PartitionChangeEvent event);

    protected abstract String getPrefix();

}
