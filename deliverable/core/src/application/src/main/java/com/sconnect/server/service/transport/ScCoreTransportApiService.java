// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.transport;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.server.common.stats.MessagesStats;
import com.sconnect.server.common.stats.StatsFactory;
import com.sconnect.server.common.stats.StatsType;
import com.sconnect.server.gen.transport.TransportProtos.TransportApiRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.TransportApiResponseMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.ScQueueResponseTemplate;
import com.sconnect.server.queue.common.DefaultScQueueResponseTemplate;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.provider.ScCoreQueueFactory;
import com.sconnect.server.queue.util.AfterStartUp;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.concurrent.ExecutorService;

/**
 * Created by ashvayka on 05.10.18.
 */
@Slf4j
@Service
@ScCoreComponent
@RequiredArgsConstructor
public class ScCoreTransportApiService {
    private final ScCoreQueueFactory scCoreQueueFactory;
    private final TransportApiService transportApiService;
    private final StatsFactory statsFactory;

    @Value("${queue.transport_api.max_pending_requests:10000}")
    private int maxPendingRequests;
    @Value("${queue.transport_api.max_requests_timeout:10000}")
    private long requestTimeout;
    @Value("${queue.transport_api.request_poll_interval:25}")
    private int responsePollDuration;
    @Value("${queue.transport_api.max_callback_threads:10}")
    private int maxCallbackThreads;

    private ExecutorService transportCallbackExecutor;
    private ScQueueResponseTemplate<ScProtoQueueMsg<TransportApiRequestMsg>,
            ScProtoQueueMsg<TransportApiResponseMsg>> transportApiTemplate;

    @PostConstruct
    public void init() {
        this.transportCallbackExecutor = SconnectExecutors.newWorkStealingPool(maxCallbackThreads, getClass());
        ScQueueProducer<ScProtoQueueMsg<TransportApiResponseMsg>> producer = scCoreQueueFactory.createTransportApiResponseProducer();
        ScQueueConsumer<ScProtoQueueMsg<TransportApiRequestMsg>> consumer = scCoreQueueFactory.createTransportApiRequestConsumer();

        String key = StatsType.TRANSPORT.getName();
        MessagesStats queueStats = statsFactory.createMessagesStats(key);

        DefaultScQueueResponseTemplate.DefaultScQueueResponseTemplateBuilder
                <ScProtoQueueMsg<TransportApiRequestMsg>, ScProtoQueueMsg<TransportApiResponseMsg>> builder = DefaultScQueueResponseTemplate.builder();
        builder.requestTemplate(consumer);
        builder.responseTemplate(producer);
        builder.maxPendingRequests(maxPendingRequests);
        builder.requestTimeout(requestTimeout);
        builder.pollInterval(responsePollDuration);
        builder.executor(transportCallbackExecutor);
        builder.stats(queueStats);
        transportApiTemplate = builder.build();
    }

    @AfterStartUp(order = AfterStartUp.REGULAR_SERVICE)
    public void onApplicationEvent(ApplicationReadyEvent applicationReadyEvent) {
        log.info("Received application ready event. Starting polling for events.");
        transportApiTemplate.subscribe();
        transportApiTemplate.launch(transportApiService);
    }

    @PreDestroy
    public void destroy() {
        if (transportApiTemplate != null) {
            transportApiTemplate.stop();
        }
        if (transportCallbackExecutor != null) {
            transportCallbackExecutor.shutdownNow();
        }
    }

}
