// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.google.common.util.concurrent.ListenableFuture;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.integration.api.SconnectPlatformIntegration;
import com.sconnect.integration.api.controller.AbstractIntegrationControllerApi;
import com.sconnect.server.queue.util.ScCoreOrIntegrationExecutorComponent;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;

@Slf4j
@ScCoreOrIntegrationExecutorComponent
@Component
public class DefaultClusterIntegrationControllerApi extends AbstractIntegrationControllerApi {

    private ExecutorService callbackExecutorService;

    @PostConstruct
    public void init() {
        callbackExecutorService = SconnectExecutors.newWorkStealingPool(20, "integration-controller-callback");
    }

    @PreDestroy
    public void destroy() {
        if (callbackExecutorService != null) {
            callbackExecutorService.shutdownNow();
        }
    }

    @Autowired
    private IntegrationManagerService integrationService;


    @Override
    public Executor getCallbackExecutor() {
        return callbackExecutorService;
    }

    @SuppressWarnings({"rawtypes"})
    @Override
    protected ListenableFuture<SconnectPlatformIntegration> getIntegrationByRoutingKey(String routingKey) {
        return integrationService.getIntegrationByRoutingKey(routingKey);
    }

}
