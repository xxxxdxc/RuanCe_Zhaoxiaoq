// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.remote;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.ListeningExecutorService;
import com.google.common.util.concurrent.MoreExecutors;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.integration.api.SconnectPlatformIntegration;
import com.sconnect.integration.api.controller.AbstractIntegrationControllerApi;
import com.sconnect.integration.service.RemoteIntegrationManagerService;
import com.sconnect.server.queue.util.ScIntegrationComponent;

import java.util.concurrent.Executor;

@ScIntegrationComponent
@Component
@Slf4j
public class RemoteIntegrationControllerApi extends AbstractIntegrationControllerApi {

    private ListeningExecutorService service;

    @Value("${executors.thread_pool_size}")
    private int executorThreadPoolSize;

    @Autowired
    private RemoteIntegrationManagerService managerService;

    @PostConstruct
    public void init() {
        this.service = MoreExecutors.listeningDecorator(SconnectExecutors.newWorkStealingPool(executorThreadPoolSize, getClass()));
    }

    @PreDestroy
    public void destroy() {
        if (this.service != null) {
            this.service.shutdown();
        }
    }

    @SuppressWarnings({"rawtypes"})
    @Override
    protected ListenableFuture<SconnectPlatformIntegration> getIntegrationByRoutingKey(String routingKey) {
        return Futures.immediateFuture(managerService.getIntegration());
    }

    @Override
    protected Executor getCallbackExecutor() {
        return service;
    }
}
