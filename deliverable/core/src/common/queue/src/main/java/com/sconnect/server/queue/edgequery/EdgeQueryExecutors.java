// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.edgequery;

import com.google.common.util.concurrent.ListeningExecutorService;
import com.google.common.util.concurrent.MoreExecutors;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.common.util.SconnectThreadFactory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

@Lazy
@Component
@Getter
@RequiredArgsConstructor
public class EdgeQueryExecutors {

    private final EdgeQueryConfig edgeQueryConfig;

    private ExecutorService consumersExecutor;
    private ExecutorService consumerTaskExecutor;
    private ScheduledExecutorService scheduler;
    private ListeningExecutorService requestExecutor;

    @PostConstruct
    private void init() {
        consumersExecutor = Executors.newCachedThreadPool(SconnectThreadFactory.forName("edgeQuery-consumer"));
        consumerTaskExecutor = SconnectExecutors.newWorkStealingPool(4, "edgeQuery-consumer-task-executor");
        scheduler = SconnectExecutors.newSingleThreadScheduledExecutor("edgeQuery-scheduler");
        requestExecutor = MoreExecutors.listeningDecorator(SconnectExecutors.newWorkStealingPool(edgeQueryConfig.getRequestExecutorSize(), "edgeQuery-requests"));
    }

    @PreDestroy
    private void destroy() {
        if (consumersExecutor != null) {
            consumersExecutor.shutdownNow();
        }
        if (consumerTaskExecutor != null) {
            consumerTaskExecutor.shutdownNow();
        }
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        if (requestExecutor != null) {
            requestExecutor.shutdownNow();
        }
    }

}
