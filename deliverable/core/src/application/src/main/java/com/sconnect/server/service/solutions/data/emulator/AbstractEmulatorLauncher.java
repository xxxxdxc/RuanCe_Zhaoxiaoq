// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.solutions.data.emulator;

import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.util.Pair;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.GroupEntity;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgDataType;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;
import com.sconnect.server.service.solutions.data.definition.EmulatorDefinition;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Data
public abstract class AbstractEmulatorLauncher<T extends GroupEntity<?>> {

    protected static final ScQueueCallback EMPTY_CALLBACK = new ScQueueCallback() {
        @Override
        public void onSuccess(ScQueueMsgMetadata metadata) {

        }

        @Override
        public void onFailure(Throwable t) {

        }
    };
    protected final T entity;
    protected final EmulatorDefinition emulatorDefinition;
    protected final ExecutorService oldTelemetryExecutor;
    protected final ScClusterService scClusterService;
    protected final PartitionService partitionService;
    protected final ScQueueProducerProvider scQueueProducerProvider;
    protected final ScServiceInfoProvider serviceInfoProvider;
    protected final TelemetrySubscriptionService tsSubService;
    protected final long publishFrequency;

    private final Emulator emulator;
    private ScheduledFuture<?> scheduledFuture;

    public AbstractEmulatorLauncher(T entity,
                                    EmulatorDefinition emulatorDefinition,
                                    ExecutorService oldTelemetryExecutor,
                                    ScClusterService scClusterService,
                                    PartitionService partitionService,
                                    ScQueueProducerProvider scQueueProducerProvider,
                                    ScServiceInfoProvider serviceInfoProvider,
                                    TelemetrySubscriptionService tsSubService) throws Exception {
        this.entity = entity;
        this.emulatorDefinition = emulatorDefinition;
        this.oldTelemetryExecutor = oldTelemetryExecutor;
        this.scClusterService = scClusterService;
        this.partitionService = partitionService;
        this.scQueueProducerProvider = scQueueProducerProvider;
        this.serviceInfoProvider = serviceInfoProvider;
        this.tsSubService = tsSubService;
        this.publishFrequency = TimeUnit.SECONDS.toMillis(Math.max(emulatorDefinition.getPublishFrequencyInSeconds(), 1));
        if (StringUtils.isEmpty(emulatorDefinition.getClazz())) {
            emulator = new BasicEmulator();
        } else {
            emulator = (Emulator) Class.forName(emulatorDefinition.getClazz()).getDeclaredConstructor().newInstance();
        }
        emulator.init(emulatorDefinition);
    }

    public CompletableFuture<Void> launch() {
        final long oldestTs = emulatorDefinition.getOldestTs(System.currentTimeMillis());
        CompletableFuture<Void> future = new CompletableFuture<>();
        oldTelemetryExecutor.submit(() -> {
            AtomicInteger pending = new AtomicInteger(1);
            try {
                if (emulator instanceof SimpleEmulator) {
                    if (oldestTs < (System.currentTimeMillis() - publishFrequency)) {
                        pushOldTelemetry(oldestTs, pending, future);
                    }
                } else if (emulator instanceof CustomEmulator customEmulator) {
                    Pair<Long, ObjectNode> telemetry = customEmulator.getNextValue();
                    while (telemetry != null) {
                        pending.incrementAndGet();
                        publishTelemetry(telemetry.getFirst(), telemetry.getSecond(), pending, future);
                        telemetry = customEmulator.getNextValue();
                    }
                }
            } catch (Exception e) {
                log.warn("Telemetry upload failed for {}", entity.getName(), e);
                future.completeExceptionally(e);
            } finally {
                if (pending.decrementAndGet() == 0 && !future.isDone()) {
                    log.trace("[{}] Telemetry emulation finished. Producer and all callbacks completed successfully", entity.getName());
                    future.complete(null);
                }
            }

            future.whenComplete((v, t) -> {
                try {
                    postProcessEntity(entity);
                } catch (Exception e) {
                    log.warn("Post-processing failed for {}", entity.getName(), e);
                }
            });

        });
        return future;
    }

    protected void postProcessEntity(T entity) {
    }

    private void pushOldTelemetry(long oldestTs, AtomicInteger pending, CompletableFuture<Void> future) throws InterruptedException {
        for (long ts = oldestTs; ts < System.currentTimeMillis(); ts += publishFrequency) {
            pending.incrementAndGet();
            publishTelemetry(ts, pending, future);
        }
    }

    private void publishTelemetry(long ts, AtomicInteger pending, CompletableFuture<Void> future) throws InterruptedException {
        ObjectNode values = ((SimpleEmulator) emulator).getValue(ts);
        publishTelemetry(ts, values, pending, future);
        Thread.sleep(emulatorDefinition.getPublishPauseInMillis());
    }

    public void stop() {
        scheduledFuture.cancel(true);
    }

    private void publishTelemetry(long ts, ObjectNode value, AtomicInteger pending, CompletableFuture<Void> future) {
        String msgData = JacksonUtil.toString(value);
        log.debug("[{}] Publishing telemetry: {}", entity.getName(), msgData);
        ScMsgMetaData md = new ScMsgMetaData();
        md.putValue("ts", Long.toString(ts));
        ScMsg scMsg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(entity.getId())
                .copyMetaData(md)
                .dataType(ScMsgDataType.JSON)
                .data(msgData)
                .build();

        ScQueueCallback callback = new ScQueueCallback() {

            @Override
            public void onSuccess(ScQueueMsgMetadata metadata) {
                log.debug("[{}] Successfully pushed message to Rule Engine for ts {}", entity.getName(), ts);
                if (pending.decrementAndGet() == 0 && !future.isDone()) {
                    log.trace("[{}] Completing emulation future from callback for msg with ts: {}", entity.getName(), ts);
                    future.complete(null);
                }
            }

            @Override
            public void onFailure(Throwable t) {
                log.warn("[{}] Telemetry upload failed for ts {}", entity.getName(), ts, t);
                if (pending.decrementAndGet() == 0 && !future.isDone()) {
                    future.completeExceptionally(t);
                }
            }
        };

        scClusterService.pushMsgToRuleEngine(entity.getTenantId(), entity.getId(), scMsg, callback);
    }
}
