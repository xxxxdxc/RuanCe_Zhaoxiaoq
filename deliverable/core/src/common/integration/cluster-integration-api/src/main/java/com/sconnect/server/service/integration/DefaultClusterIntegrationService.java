// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.google.common.util.concurrent.ListeningScheduledExecutorService;
import com.google.common.util.concurrent.MoreExecutors;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.ScApplicationEventListener;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;
import com.sconnect.server.queue.provider.ScCoreIntegrationExecutorQueueFactory;
import com.sconnect.server.queue.settings.ScQueueIntegrationExecutorSettings;
import com.sconnect.server.queue.util.AfterStartUp;
import com.sconnect.server.queue.util.ScCoreOrIntegrationExecutorComponent;
import com.sconnect.server.queue.util.ScPackCallback;
import com.sconnect.server.queue.util.ScPackProcessingContext;
import com.sconnect.server.service.cache.IntegrationExecutorCacheStartupService;

import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@ScCoreOrIntegrationExecutorComponent
@Service
public class DefaultClusterIntegrationService extends ScApplicationEventListener<PartitionChangeEvent> implements ClusterIntegrationService {

    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScQueueIntegrationExecutorSettings integrationNotificationSettings;
    private final ScCoreIntegrationExecutorQueueFactory queueFactory;
    private final IntegrationManagerService integrationManagerService;

    @Autowired(required = false)
    private IntegrationExecutorCacheStartupService cacheStartupService;

    private final Map<IntegrationType, Queue<Set<TopicPartitionInfo>>> subscribeEventsMap = new ConcurrentHashMap<>();

    public DefaultClusterIntegrationService(ScServiceInfoProvider serviceInfoProvider,
                                            ScQueueIntegrationExecutorSettings integrationNotificationSettings,
                                            ScCoreIntegrationExecutorQueueFactory queueFactory,
                                            IntegrationManagerService integrationManagerService) {
        this.serviceInfoProvider = serviceInfoProvider;
        this.integrationNotificationSettings = integrationNotificationSettings;
        this.queueFactory = queueFactory;
        this.integrationManagerService = integrationManagerService;
    }

    private volatile ExecutorService consumersExecutor;
    private volatile ExecutorService notificationsConsumerExecutor;
    private volatile ExecutorService startupExecutor;
    private volatile ListeningScheduledExecutorService queueExecutor;
    private final ConcurrentMap<IntegrationType, ScQueueConsumer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>>> consumers = new ConcurrentHashMap<>();
    private volatile ScQueueConsumer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> nfConsumer;

    private volatile boolean stopped = false;
    private volatile List<IntegrationType> supportedIntegrationTypes;

    private volatile boolean started = false;
    private final Queue<PartitionChangeEvent> pendingEvents = new ConcurrentLinkedQueue<>();

    @PostConstruct
    public void init() {
        supportedIntegrationTypes = serviceInfoProvider.getSupportedIntegrationTypes();
        queueExecutor = MoreExecutors.listeningDecorator(SconnectExecutors.newSingleThreadScheduledExecutor("scheduler-service"));
        notificationsConsumerExecutor = Executors.newSingleThreadExecutor(SconnectThreadFactory.forName("ie-nf-consumer"));
        consumersExecutor = Executors.newCachedThreadPool(SconnectThreadFactory.forName("ie-downlink-consumer"));
        startupExecutor = Executors.newSingleThreadExecutor(SconnectThreadFactory.forName("ie-startup"));
        nfConsumer = queueFactory.createToIntegrationExecutorNotificationsMsgConsumer();
        for (IntegrationType integrationType : supportedIntegrationTypes) {
            consumers.computeIfAbsent(integrationType, queueName -> queueFactory.createToIntegrationExecutorDownlinkMsgConsumer(integrationType));
        }
    }

    @PreDestroy
    public void stop() {
        stopped = true;
        if (nfConsumer != null) {
            nfConsumer.unsubscribe();
        }
        consumers.values().forEach(ScQueueConsumer::unsubscribe);
        if (queueExecutor != null) {
            queueExecutor.shutdownNow();
        }
        if (notificationsConsumerExecutor != null) {
            notificationsConsumerExecutor.shutdownNow();
        }
        if (consumersExecutor != null) {
            consumersExecutor.shutdownNow();
        }
        if (startupExecutor != null) {
            startupExecutor.shutdownNow();
        }
    }

    @Override
    protected void onScApplicationEvent(PartitionChangeEvent event) {
        log.debug("Received partition change event: {}", event);
        if (!started) {
            // Add to queue FIRST, then check again
            pendingEvents.add(event);
            if (!started) {
                log.debug("Integration Executor not started yet, event queued for later: {}", event);
                return; // doStartup() will drain the queue
            }
            // started became true after we added - fall through to drain
        }
        // Either already started or just became started - drain and process the latest pending
        drainPendingEvents();
    }

    private void drainPendingEvents() {
        // Each PartitionChangeEvent carries a full partition snapshot for SC_INTEGRATION_EXECUTOR,
        // so earlier pending events are superseded — discard them and process only the latest.
        PartitionChangeEvent latest = null;
        PartitionChangeEvent event;
        while ((event = pendingEvents.poll()) != null) {
            latest = event;
        }
        if (latest == null) {
            return;
        }
        try {
            processPartitionChangeEvent(latest);
        } catch (Throwable t) {
            log.error("Failed to handle partition change event: {}", latest, t);
        }
    }

    private void processPartitionChangeEvent(PartitionChangeEvent event) {
        event.getNewPartitions().forEach(((queueKey, partitions) -> {
            IntegrationType type = IntegrationType.valueOf(queueKey.getQueueName());
            subscribeEventsMap.computeIfAbsent(type, t -> new ConcurrentLinkedQueue<>()).add(partitions);
            queueExecutor.submit(() -> refreshIntegrationsByType(type));
            var consumer = consumers.get(type);
            if (consumer != null) {
                consumer.subscribe(partitions);
            } else {
                log.warn("No consumer found for integration type: {}", type);
            }
        }));
    }

    @AfterStartUp(order = AfterStartUp.REGULAR_SERVICE)
    public void onApplicationEvent(ApplicationReadyEvent event) {
        startupExecutor.execute(this::doStartup);
    }

    private void doStartup() {
        try {
            if (cacheStartupService != null) {
                cacheStartupService.preloadCaches();
            }

            boolean supported = !supportedIntegrationTypes.isEmpty();

            if (supported || serviceInfoProvider.isService(ServiceType.SC_CORE)) {
                log.debug("Subscribing to notifications: {}", nfConsumer.getTopic());
                this.nfConsumer.subscribe();
                launchNotificationsConsumer();
            }

            if (supported) {
                launchMainConsumers();
            }

            log.info("Integration Executor startup completed. Ready to handle partition changes.");
        } catch (Exception e) {
            log.error("Failed to complete Integration Executor startup. Will continue in degraded mode.", e);
        } finally {
            // Mark as started and drain pending events even on failure, so that partition change events are not stuck in the queue forever.
            // After started=true, any new events will drain themselves in onScApplicationEvent().
            // ConcurrentLinkedQueue.poll() is atomic, so each event is processed exactly once.
            started = true;
            drainPendingEvents();
        }
    }

    @Override
    protected boolean filterScApplicationEvent(PartitionChangeEvent event) {
        return ServiceType.SC_INTEGRATION_EXECUTOR.equals(event.getServiceType());
    }

    protected void launchMainConsumers() {
        consumers.forEach((integrationType, consumer) -> launchConsumer(consumer, integrationType));
    }

    void launchConsumer(ScQueueConsumer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> consumer, IntegrationType integrationType) {
        consumersExecutor.execute(() -> consumerLoop(consumer, integrationType));
    }

    void consumerLoop(ScQueueConsumer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> consumer, IntegrationType integrationType) {
        SconnectThreadFactory.updateCurrentThreadName(integrationType.name());

        // Wait for caches to be preloaded before processing messages (only in Integration Executor)
        if (cacheStartupService != null) {
            try {
                log.debug("[{}] Waiting for Integration Executor caches to be ready...", integrationType);
                cacheStartupService.awaitCacheReady();
                log.debug("[{}] Integration Executor caches are ready, starting message processing", integrationType);
            } catch (InterruptedException e) {
                log.error("[{}] Interrupted while waiting for caches to be ready", integrationType, e);
                Thread.currentThread().interrupt();
                return;
            }
        }

        long pollDuration = integrationNotificationSettings.getPollInterval();
        long processingTimeout = integrationNotificationSettings.getPackProcessingTimeout();
        while (!stopped && !consumer.isStopped()) {
            try {
                List<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> msgs = consumer.poll(pollDuration);
                if (msgs.isEmpty()) {
                    continue;
                }
                ConcurrentMap<UUID, ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> pendingMap = msgs.stream().collect(
                        Collectors.toConcurrentMap(s -> UUID.randomUUID(), Function.identity()));
                CountDownLatch processingTimeoutLatch = new CountDownLatch(1);
                ScPackProcessingContext<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> ctx = new ScPackProcessingContext<>(
                        processingTimeoutLatch, pendingMap, new ConcurrentHashMap<>());
                pendingMap.forEach((id, msg) -> {
                    log.trace("[{}] Creating downlink callback for message: {}", id, msg.getValue());
                    ScCallback callback = new ScPackCallback<>(id, ctx);
                    try {
                        handleDownlink(msg, callback);
                    } catch (Throwable e) {
                        log.warn("[{}] Failed to process notification: {}", id, msg, e);
                        callback.onFailure(e);
                    }
                });
                if (!processingTimeoutLatch.await(processingTimeout, TimeUnit.MILLISECONDS)) {
                    ctx.getAckMap().forEach((id, msg) -> log.warn("[{}] Timeout to process downlink: {}", id, msg.getValue()));
                    ctx.getFailedMap().forEach((id, msg) -> log.warn("[{}] Failed to process downlink: {}", id, msg.getValue()));
                }
                consumer.commit();
            } catch (Exception e) {
                if (!stopped) {
                    log.warn("Failed to obtain downlink messages from queue.", e);
                    try {
                        Thread.sleep(pollDuration);
                    } catch (InterruptedException e2) {
                        log.trace("Failed to wait until the server has capacity to handle new downlink messages", e2);
                    }
                }
            }
        }
        log.info("SConnect Integration Downlink Consumer stopped.");
    }

    protected void launchNotificationsConsumer() {
        notificationsConsumerExecutor.submit(() -> {
            long pollDuration = integrationNotificationSettings.getPollInterval();
            long processingTimeout = integrationNotificationSettings.getPackProcessingTimeout();
            while (!stopped) {
                try {
                    List<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> msgs = nfConsumer.poll(pollDuration);
                    if (msgs.isEmpty()) {
                        continue;
                    }
                    ConcurrentMap<UUID, ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> pendingMap = msgs.stream().collect(
                            Collectors.toConcurrentMap(s -> UUID.randomUUID(), Function.identity()));
                    CountDownLatch processingTimeoutLatch = new CountDownLatch(1);
                    ScPackProcessingContext<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> ctx = new ScPackProcessingContext<>(
                            processingTimeoutLatch, pendingMap, new ConcurrentHashMap<>());
                    pendingMap.forEach((id, msg) -> {
                        log.trace("[{}] Creating notification callback for message: {}", id, msg.getValue());
                        ScCallback callback = new ScPackCallback<>(id, ctx);
                        try {
                            handleNotification(id, msg, callback);
                        } catch (Throwable e) {
                            log.warn("[{}] Failed to process notification: {}", id, msg, e);
                            callback.onFailure(e);
                        }
                    });
                    if (!processingTimeoutLatch.await(processingTimeout, TimeUnit.MILLISECONDS)) {
                        ctx.getAckMap().forEach((id, msg) -> log.warn("[{}] Timeout to process notification: {}", id, msg.getValue()));
                        ctx.getFailedMap().forEach((id, msg) -> log.warn("[{}] Failed to process notification: {}", id, msg.getValue()));
                    }
                    nfConsumer.commit();
                } catch (Exception e) {
                    if (!stopped) {
                        log.warn("Failed to obtain notifications from queue.", e);
                        try {
                            Thread.sleep(pollDuration);
                        } catch (InterruptedException e2) {
                            log.trace("Failed to wait until the server has capacity to handle new notifications", e2);
                        }
                    }
                }
            }
            log.info("SConnect Integration Notifications Consumer stopped.");
        });
    }

    private void handleDownlink(ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg> msg, ScCallback callback) {
        log.trace("Received downlink: {}", msg);
        var downlinkMsg = msg.getValue();
        if (downlinkMsg.hasDownlinkMsg()) {
            integrationManagerService.handleDownlink(downlinkMsg.getDownlinkMsg(), callback);
        } else if (downlinkMsg.hasValidationRequestMsg()) {
            integrationManagerService.handleValidationRequest(downlinkMsg.getValidationRequestMsg(), callback);
        } else {
            callback.onSuccess();
        }
    }

    private void handleNotification(UUID id, ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg> msg, ScCallback callback) {
        ToIntegrationExecutorNotificationMsg nf = msg.getValue();
        handleComponentLifecycleMsg(id, ProtoUtils.fromProto(nf.getComponentLifecycle()));
        callback.onSuccess();
    }

    protected void handleComponentLifecycleMsg(UUID id, ScActorMsg actorMsg) {
        if (actorMsg instanceof ComponentLifecycleMsg componentLifecycleMsg) {
            log.info("[{}][{}][{}] Received Lifecycle event: {}", componentLifecycleMsg.getTenantId(),
                    componentLifecycleMsg.getEntityId().getEntityType(),
                    componentLifecycleMsg.getEntityId(), componentLifecycleMsg.getEvent());
            integrationManagerService.handleComponentLifecycleMsg(componentLifecycleMsg);
        }
        log.trace("[{}] Forwarding message to App Actor {}", id, actorMsg);
    }

    private void refreshIntegrationsByType(IntegrationType type) {
        try {
            Set<TopicPartitionInfo> partitions = getLatestPartitionsFromQueue(type);
            if (partitions != null) {
                integrationManagerService.refresh(type, partitions);
            }
        } catch (Throwable t) {
            log.warn("[{}] Failed to refresh integrations", type, t);
        }
    }

    private Set<TopicPartitionInfo> getLatestPartitionsFromQueue(IntegrationType type) {
        var queue = subscribeEventsMap.get(type);
        log.debug("[{}] getLatestPartitionsFromQueue, queue size {}", type, queue.size());
        Set<TopicPartitionInfo> partitions = null;
        while (!queue.isEmpty()) {
            partitions = queue.poll();
            log.debug("[{}] polled from the queue partitions {}", type, partitions);
        }
        log.debug("[{}] getLatestPartitionsFromQueue, partitions {}", type, partitions);
        return partitions;
    }

}
