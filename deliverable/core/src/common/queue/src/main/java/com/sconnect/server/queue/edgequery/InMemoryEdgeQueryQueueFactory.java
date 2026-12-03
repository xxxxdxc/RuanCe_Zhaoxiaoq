// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.edgequery;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.stats.StatsFactory;
import com.sconnect.server.common.stats.StatsType;
import com.sconnect.server.gen.transport.TransportProtos.FromEdgeQueryMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueHandler;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.PartitionedQueueResponseTemplate;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.memory.InMemoryStorage;
import com.sconnect.server.queue.memory.InMemoryScQueueConsumer;
import com.sconnect.server.queue.memory.InMemoryScQueueProducer;

@Component
@InMemoryEdgeQueryComponent
@RequiredArgsConstructor
public class InMemoryEdgeQueryQueueFactory implements EdgeQueryQueueFactory {

    private final InMemoryStorage storage;
    private final EdgeQueryConfig edgeQueryConfig;
    private final EdgeQueryExecutors edgeQueryExecutors;
    private final StatsFactory statsFactory;
    private final ScQueueAdmin queueAdmin;

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryEventsConsumer() {
        return new InMemoryScQueueConsumer<>(storage, edgeQueryConfig.getEventsTopic());
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryEventsToBackupConsumer() {
        throw new UnsupportedOperationException();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryStateConsumer() {
        throw new UnsupportedOperationException();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryStateProducer() {
        throw new UnsupportedOperationException();
    }

    @Override
    public PartitionedQueueResponseTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> createEdgeQueryResponseTemplate(ScQueueHandler<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> handler) {
        ScQueueProducer<ScProtoQueueMsg<FromEdgeQueryMsg>> responseProducer = new InMemoryScQueueProducer<>(storage, edgeQueryConfig.getResponsesTopic());
        return PartitionedQueueResponseTemplate.<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>>builder()
                .key("edgeQuery")
                .handler(handler)
                .requestsTopic(edgeQueryConfig.getRequestsTopic())
                .consumerCreator(tpi -> new InMemoryScQueueConsumer<>(storage, edgeQueryConfig.getRequestsTopic()))
                .responseProducer(responseProducer)
                .pollInterval(edgeQueryConfig.getPollInterval())
                .requestTimeout(edgeQueryConfig.getMaxRequestTimeout())
                .maxPendingRequests(edgeQueryConfig.getMaxPendingRequests())
                .consumerExecutor(edgeQueryExecutors.getConsumersExecutor())
                .callbackExecutor(edgeQueryExecutors.getRequestExecutor())
                .consumerTaskExecutor(edgeQueryExecutors.getConsumerTaskExecutor())
                .stats(statsFactory.createMessagesStats(StatsType.EDGEQUERY.getName()))
                .build();
    }

    @Override
    public ScQueueAdmin getEdgeQueryQueueAdmin() {
        return queueAdmin;
    }

}
