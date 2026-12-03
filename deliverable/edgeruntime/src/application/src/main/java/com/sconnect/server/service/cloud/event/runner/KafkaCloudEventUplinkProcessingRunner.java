// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.event.runner;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.ToCloudEventMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.QueueConsumerManager;
import com.sconnect.server.queue.provider.ScCloudEventQueueFactory;
import com.sconnect.server.queue.settings.ScQueueCloudEventSettings;
import com.sconnect.server.queue.settings.ScQueueCloudEventTSSettings;
import com.sconnect.server.service.cloud.event.sender.GrpcCloudEventUplinkSender;
import com.sconnect.server.service.cloud.info.EdgeInfoHolder;
import com.sconnect.server.service.cloud.rpc.CloudEventStorageSettings;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
@Slf4j
@RequiredArgsConstructor
@ConditionalOnExpression("'${queue.type:null}'=='kafka'")
public class KafkaCloudEventUplinkProcessingRunner implements CloudEventUplinkProcessingRunner {

    private final ScQueueCloudEventTSSettings scQueueCloudEventTSSettings;
    private final ScQueueCloudEventSettings scQueueCloudEventSettings;
    private final CloudEventStorageSettings cloudEventStorageSettings;
    private final ScCloudEventQueueFactory scCloudEventQueueProvider;
    private final GrpcCloudEventUplinkSender cloudEventUplinkSender;
    private final EdgeInfoHolder edgeInfo;

    private QueueConsumerManager<ScProtoQueueMsg<TransportProtos.ToCloudEventMsg>> consumer;
    private QueueConsumerManager<ScProtoQueueMsg<TransportProtos.ToCloudEventMsg>> tsConsumer;

    private ExecutorService consumerExecutor;
    private ExecutorService tsConsumerExecutor;

    @Override
    public void init() {
        if (consumer == null) {
            this.consumerExecutor = Executors.newSingleThreadExecutor(SconnectThreadFactory.forName("cloud-event-consumer"));
            this.consumer = QueueConsumerManager.<ScProtoQueueMsg<ToCloudEventMsg>>builder()
                    .name("SConnect Cloud Events")
                    .msgPackProcessor(this::processUplinkMessages)
                    .pollInterval(scQueueCloudEventSettings.getPollInterval())
                    .consumerCreator(scCloudEventQueueProvider::createCloudEventMsgConsumer)
                    .consumerExecutor(consumerExecutor)
                    .threadPrefix("cloud-events")
                    .readinessCheck(this::isReadyToProcessGeneralEvents)
                    .build();
            consumer.subscribe();
            consumer.launch();
        }
        if (tsConsumer == null) {
            this.tsConsumerExecutor = Executors.newSingleThreadExecutor(SconnectThreadFactory.forName("ts-cloud-event-consumer"));
            this.tsConsumer = QueueConsumerManager.<ScProtoQueueMsg<TransportProtos.ToCloudEventMsg>>builder()
                    .name("SConnect TS Cloud Events")
                    .msgPackProcessor(this::processTsUplinkMessages)
                    .pollInterval(scQueueCloudEventTSSettings.getPollInterval())
                    .consumerCreator(scCloudEventQueueProvider::createCloudEventTSMsgConsumer)
                    .consumerExecutor(tsConsumerExecutor)
                    .threadPrefix("ts-cloud-events")
                    .readinessCheck(this::isReadyToProcessTsEvents)
                    .build();
            tsConsumer.subscribe();
            tsConsumer.launch();
        }
    }

    @Override
    @PreDestroy
    public void shutdown() {
        if (consumer != null) {
            consumer.stop();
            consumer = null;
            consumerExecutor.shutdown();
        }

        if (tsConsumer != null) {
            tsConsumer.stop();
            tsConsumer = null;
            tsConsumerExecutor.shutdown();
        }
    }

    private void processUplinkMessages(List<ScProtoQueueMsg<ToCloudEventMsg>> msgs,
                                       ScQueueConsumer<ScProtoQueueMsg<ToCloudEventMsg>> consumer) {
        boolean isProcessed = false;
        int attempt = 1;
        do {
            log.trace("[{}] Trying to process general uplink messages, attempt: {}", edgeInfo.getTenantId(), attempt++);

            if (canProcessGeneralMessages()) {
                edgeInfo.setGeneralProcessInProgress(true);
                isProcessed = doProcessMessages(msgs, consumer, true);
                edgeInfo.setGeneralProcessInProgress(false);
            } else {
                log.debug("[{}] Waiting: initialized={}, syncInProgress={}", edgeInfo.getTenantId(), edgeInfo.isInitialized(), edgeInfo.isSyncInProgress());
            }

            if (!isProcessed) {
                sleep();
            }
        } while (!isProcessed && !consumer.isStopped());
    }

    private void processTsUplinkMessages(List<ScProtoQueueMsg<TransportProtos.ToCloudEventMsg>> msgs,
                                         ScQueueConsumer<ScProtoQueueMsg<ToCloudEventMsg>> consumer) {
        boolean isProcessed = false;

        do {
            log.trace("[{}] Trying to process TS uplink messages", edgeInfo.getTenantId());

            if (canProcessTsMessages()) {
                isProcessed = doProcessMessages(msgs, consumer, false);
            } else {
                log.debug("[{}] Waiting: initialized={}, syncInProgress={}, generalInProgress={}",
                        edgeInfo.getTenantId(), edgeInfo.isInitialized(), edgeInfo.isSyncInProgress(), edgeInfo.isGeneralProcessInProgress());
            }

            if (!isProcessed) {
                sleep();
            }
        } while (!isProcessed && !consumer.isStopped());
    }

    // Readiness gates so the cloud-event consumers pause polling (instead of polling and risking event loss/interruption)
    // while a full sync is in progress. Mirrors the edge-event consumer gate in KafkaEdgeGrpcSession.
    private boolean isReadyToProcessGeneralEvents() {
        return edgeInfo.isInitialized() && !edgeInfo.isSyncInProgress();
    }

    private boolean isReadyToProcessTsEvents() {
        return edgeInfo.isInitialized() && !edgeInfo.isSyncInProgress() && !edgeInfo.isGeneralProcessInProgress();
    }

    private void sleep() {
        try {
            Thread.sleep(cloudEventStorageSettings.getNoRecordsSleepInterval());
        } catch (InterruptedException interruptedException) {
            log.trace("Interrupted while waiting to retry uplink processing", interruptedException);
        }
    }

    private boolean doProcessMessages(List<ScProtoQueueMsg<TransportProtos.ToCloudEventMsg>> msgs,
                                      ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToCloudEventMsg>> consumer,
                                      boolean isGeneralMsg) {
        List<CloudEvent> cloudEvents = convertQueueMsgsToCloudEvents(msgs);
        boolean isInterrupted;
        try {
            isInterrupted = cloudEventUplinkSender.sendCloudEvents(cloudEvents, isGeneralMsg).get();
        } catch (Exception e) {
            log.error("Failed to process all uplink messages", e);
            return false;
        }
        if (isInterrupted) {
            log.warn("[{}] Send uplink messages task was interrupted", edgeInfo.getTenantId());
            return false;
        } else {
            consumer.commit();
            log.trace("[{}] Successfully processed {} uplink messages (type={})", edgeInfo.getTenantId(), cloudEvents.size(), isGeneralMsg ? "GENERAL" : "TS");
            return true;
        }
    }

    private List<CloudEvent> convertQueueMsgsToCloudEvents(List<ScProtoQueueMsg<ToCloudEventMsg>> msgs) {
        return msgs.stream()
                .map(msg -> ProtoUtils.fromProto(msg.getValue().getCloudEventMsg()))
                .toList();
    }

    private boolean canProcessTsMessages() {
        return edgeInfo.isInitialized() && !edgeInfo.isSyncInProgress() && !edgeInfo.isGeneralProcessInProgress();
    }

    private boolean canProcessGeneralMessages() {
        return edgeInfo.isInitialized() && !edgeInfo.isSyncInProgress();
    }

}
