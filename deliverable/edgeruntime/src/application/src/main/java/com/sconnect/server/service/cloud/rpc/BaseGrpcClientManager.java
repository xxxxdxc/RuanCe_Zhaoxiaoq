// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.cloud.rpc;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.MoreExecutors;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.edge.rpc.EdgeRpcClient;
import com.sconnect.server.common.data.edge.EdgeSettings;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.dao.cloud.EdgeSettingsService;
import com.sconnect.server.dao.edge.stats.CloudStatsCounterService;
import com.sconnect.server.dao.edge.stats.CloudStatsKey;
import com.sconnect.server.dao.eventsourcing.GrpcConnectionEstablishedEvent;
import com.sconnect.server.dao.eventsourcing.InterruptSendUplinkEvent;
import com.sconnect.server.dao.eventsourcing.StopCloudEventProcessingEvent;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;
import com.sconnect.server.gen.edge.v1.EdgeConfiguration;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.gen.edge.v1.UplinkResponseMsg;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.ScApplicationEventListener;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;
import com.sconnect.server.service.cloud.DownlinkMessageService;
import com.sconnect.server.service.cloud.DownlinkMsgProcessedCallback;
import com.sconnect.server.service.cloud.config.EdgeConfigurationHandler;
import com.sconnect.server.service.cloud.info.EdgeInfoHolder;
import com.sconnect.server.service.cloud.info.PendingUplinkMsgPackHolder;

import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;


@Service
@Slf4j
@RequiredArgsConstructor
public class BaseGrpcClientManager extends ScApplicationEventListener<PartitionChangeEvent> implements GrpcClientManager {

    private static final String RATE_LIMIT_REACHED = "Rate limit reached";


    private final EdgeRpcClient edgeRpcClient;
    private final EdgeInfoHolder edgeInfo;
    private final PendingUplinkMsgPackHolder pendingMsgs;
    private final CloudStatsCounterService statsCounterService;
    private final PartitionService partitionService;
    private final ApplicationEventPublisher eventPublisher;
    private final ConnectionStatusManager connectionStatusManager;
    private final ConfigurableApplicationContext context;
    private final EdgeConfigurationHandler edgeConfigurationHandler;
    private final DownlinkMessageService downlinkMessageService;
    private final EdgeSettingsService edgeSettingsService;

    @Autowired
    @Lazy

    private ScheduledExecutorService shutdownExecutor;
    private ScheduledExecutorService reconnectExecutor;
    private ScheduledFuture<?> reconnectFuture;
    // Connect state is publish-only: written on the partition-event thread, read on the connect and the
    // shutdown threads. Volatile is enough because no read-modify-write has to span both fields.
    private volatile ScheduledExecutorService connectExecutor;
    private volatile ScheduledFuture<?> connectFuture;
    private final Lock reconnectLock = new ReentrantLock();
    private boolean reconnecting;
    private long currentReconnectTimeoutMs;

    @Override
    protected void onScApplicationEvent(PartitionChangeEvent event) {
        if (ServiceType.SC_CORE.equals(event.getServiceType())) {
            establishRpcConnection();
        }
    }

    @PreDestroy
    private void destroy() {
        edgeInfo.resetProcessingFlags();
        // Must happen before edgeRpcClient.disconnect(false) below: shutting down the channel fires the
        // gRPC onError callback, which calls scheduleReconnect. Clearing the executor under reconnectLock
        // first makes that callback a no-op instead of a reject on an already shut down executor.
        shutdownReconnect();
        shutdownConnect();

        if (shutdownExecutor != null) {
            shutdownExecutor.shutdownNow();
            shutdownExecutor = null;
        }

        connectionStatusManager.updateConnectivityStatus(false);

        EdgeSettings currentEdgeSettings = edgeInfo.getSettings();
        String edgeId = currentEdgeSettings != null ? currentEdgeSettings.getEdgeId() : "";
        log.info("[{}] Starting destroying process", edgeId);
        try {
            edgeRpcClient.disconnect(false);
        } catch (Exception e) {
            log.error("Exception during disconnect", e);
        }
        log.info("[{}] Destroy was successful", edgeId);
    }

    @Override
    public void sendUplinkMsg(UplinkMsg msg) {
        double serverMaxInboundMessageSize = edgeRpcClient.getServerMaxInboundMessageSize();

        if (serverMaxInboundMessageSize == 0 || msg.getSerializedSize() <= serverMaxInboundMessageSize) {
            edgeRpcClient.sendUplinkMsg(msg);
        } else {
            log.error("Uplink msg size [{}] exceeds server max inbound message size [{}]. Skipping this message. " +
                            "Please increase value of EDGES_RPC_MAX_INBOUND_MESSAGE_SIZE env variable on the server and restart it. Message {}",
                    msg.getSerializedSize(), serverMaxInboundMessageSize, msg);
            statsCounterService.recordEvent(CloudStatsKey.UPLINK_MSGS_PERMANENTLY_FAILED, edgeInfo.getTenantId(), 1);
            pendingMsgs.markAsProcessed(msg.getUplinkMsgId());
        }
    }

    @Override
    public boolean isConnected() {
        return edgeRpcClient.isConnected();
    }

    @Override
    public void establishRpcConnection() {
        if (connectFuture != null) {
            connectFuture.cancel(true);
            connectFuture = null;
        }
        if (connectExecutor == null) {
            ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, SconnectThreadFactory.forName("cloud-manager-connect"));
            // Otherwise a retry queued here would still run after destroy and resurrect the manager.
            executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
            connectExecutor = executor;
        }
        connectFuture = connectExecutor.schedule(() -> {
            try {
                synchronized (this) {
                    if (!isSystemTenantPartitionMine()) {
                        onDestroy();
                        return;
                    }
                    edgeInfo.resetProcessingFlags();
                    if (!edgeInfo.isInitialized() && !edgeInfo.isInitInProgress() && validateRoutingKeyAndSecret()) {
                        connectToServerAndLaunchEventsProcessing();
                    }
                }
            } catch (Exception e) {
                log.error("Failed to establish Cloud Edge service", e);
            }
        }, edgeInfo.getReconnectTimeoutMs(), TimeUnit.MILLISECONDS);
    }

    private void connectToServerAndLaunchEventsProcessing() {
        edgeInfo.setInitInProgress(true);
        try {
            log.info("Starting Cloud Edge service");
            // A previous attempt may have left its reconnect executor running: scheduleReconnect resets the
            // processing flags, so a PartitionChangeEvent can re-enter here without destroy() having run.
            // Replace it instead of orphaning its threads, and do it before connect() so that callbacks
            // fired during connect always see the current executor.
            shutdownReconnect();
            underReconnectLock(() -> reconnectExecutor =
                    Executors.newSingleThreadScheduledExecutor(SconnectThreadFactory.forName("cloud-manager-reconnect")));
            edgeRpcClient.connect(edgeInfo.getRoutingKey(), edgeInfo.getRoutingSecret(),
                    this::onUplinkResponse,
                    this::onEdgeUpdate,
                    this::onDownlink,
                    this::scheduleReconnect);
            launchCloudEventsProcessing();
        } catch (Exception e) {
            log.error("Failed to establish connection to cloud", e);
            shutdownReconnect();
            connectExecutor.schedule(this::establishRpcConnection, edgeInfo.getReconnectTimeoutMs(), TimeUnit.MILLISECONDS);
        }
    }

    private void scheduleReconnect(Exception e) {
        startReconnectLoop(e, true);
    }

    private void rearmReconnectPreservingBackoff(Exception e) {
        startReconnectLoop(e, false);
    }

    private void startReconnectLoop(Exception e, boolean resetBackoff) {
        edgeInfo.resetProcessingFlags();
        connectionStatusManager.updateConnectivityStatus(false);

        // Only start a reconnect loop if one is not already running. Reconnect attempts that fail
        // asynchronously call this method again via the onError callback - those are no-ops here.
        underReconnectLock(() -> {
            if (reconnectFuture == null && reconnectExecutor != null) {
                reconnecting = true;
                if (resetBackoff || currentReconnectTimeoutMs <= 0) {
                    currentReconnectTimeoutMs = edgeInfo.getReconnectTimeoutMs();
                }
                scheduleReconnectAttempt(e);
            }
        });
    }

    // Must be called while holding reconnectLock.
    private void scheduleReconnectAttempt(Exception e) {
        ScheduledExecutorService executor = reconnectExecutor;
        if (!reconnecting || executor == null) {
            return;
        }
        reconnectFuture = executor.schedule(() -> {
            log.info("Trying to reconnect due to the error: ", e);
            try {
                edgeRpcClient.disconnect(true);
                tryInitOfflineMode();
            } catch (Exception ex) {
                log.error("Exception during disconnect: ", ex);
            }
            try {
                edgeRpcClient.connect(edgeInfo.getRoutingKey(), edgeInfo.getRoutingSecret(),
                        this::onUplinkResponse,
                        this::onEdgeUpdate,
                        this::onDownlink,
                        this::scheduleReconnect);
            } catch (Exception ex) {
                log.error("Exception during connect: ", ex);
            }
            // Exponential backoff: a failed attempt (native/heap pressure, unreachable cloud) grows
            // the delay up to a cap, so a stuck Edge is not hammering reconnect once per interval.
            // A successful connect stops the loop via onEdgeUpdate -> reconnecting=false.
            underReconnectLock(() -> {
                if (reconnecting) {
                    currentReconnectTimeoutMs = Math.min(currentReconnectTimeoutMs * 2, edgeInfo.getReconnectMaxTimeoutMs());
                    scheduleReconnectAttempt(e);
                }
            });
        }, applyJitter(currentReconnectTimeoutMs), TimeUnit.MILLISECONDS);
    }

    // Randomizes the delay by ±reconnect_jitter_factor so that a fleet of edges that lost the cloud at the
    // same moment does not retry in synchronized waves. Jitter is applied to the scheduled value only -
    // currentReconnectTimeoutMs stays the clean base, so the randomness never compounds across attempts.
    private long applyJitter(long delayMs) {
        long offset = (long) (delayMs * edgeInfo.getReconnectJitterFactor());
        if (offset <= 0) {
            return delayMs;
        }
        return ThreadLocalRandom.current().nextLong(Math.max(0, delayMs - offset), delayMs + offset + 1);
    }

    // Stops any in-progress reconnect loop and clears its state. Safe to call when no loop is running.
    private void cancelReconnect() {
        underReconnectLock(() -> {
            reconnecting = false;
            if (reconnectFuture != null) {
                reconnectFuture.cancel(true);
                reconnectFuture = null;
            }
        });
    }

    // shutdown(), not shutdownNow(): destroy() may itself be running on this executor's thread.
    private void shutdownConnect() {
        if (connectFuture != null) {
            connectFuture.cancel(false);
            connectFuture = null;
        }
        if (connectExecutor != null) {
            connectExecutor.shutdown();
            connectExecutor = null;
        }
    }

    // Stops the reconnect loop and disposes of its executor, so that a gRPC callback arriving afterwards
    // cannot resurrect the loop or reject on a shut down executor.
    private void shutdownReconnect() {
        underReconnectLock(() -> {
            reconnecting = false;
            if (reconnectFuture != null) {
                reconnectFuture.cancel(true);
                reconnectFuture = null;
            }
            if (reconnectExecutor != null) {
                reconnectExecutor.shutdownNow();
                reconnectExecutor = null;
            }
        });
    }

    // All reconnect state (reconnecting/reconnectFuture/currentReconnectTimeoutMs/reconnectExecutor) is
    // guarded by reconnectLock, since it is touched from gRPC callback threads, the connect thread and
    // the reconnect thread.
    private void underReconnectLock(Runnable action) {
        reconnectLock.lock();
        try {
            action.run();
        } finally {
            reconnectLock.unlock();
        }
    }

    private void tryInitOfflineMode() {
        if (!edgeInfo.isOfflineInitialized()) {
            EdgeSettings edgeSettings = edgeSettingsService.findEdgeSettings();
            if (edgeSettings != null) {
                edgeInfo.setOfflineInitialized(true);
            }
        }
    }

    private void onDownlink(DownlinkMsg downlinkMsg) {
        // Keeps the in-memory customer id in step with the cloud. The ownership change itself is
        // delivered by the regular edge assignment / change-owner event flow, so it must not trigger a
        // sync request: a sync interrupts general downlink delivery and blocks uplink processing on both sides.
        updateCustomerIdIfRequired(downlinkMsg);
        if (edgeInfo.isSyncInProgress() && downlinkMsg.hasSyncCompletedMsg()) {
            log.trace("[{}] downlinkMsg hasSyncCompletedMsg = true", downlinkMsg);
            edgeInfo.setSyncInProgress(false);
            edgeInfo.setPerformInitialSyncRequired(false);
        }
        Futures.addCallback(
                downlinkMessageService.processDownlinkMsg(edgeInfo.getTenantId(), edgeInfo.getCustomerId(), downlinkMsg, edgeInfo.getSettings()),
                new DownlinkMsgProcessedCallback(edgeRpcClient, edgeInfo, downlinkMsg),
                MoreExecutors.directExecutor());
    }

    private void updateCustomerIdIfRequired(DownlinkMsg downlinkMsg) {
        if (downlinkMsg.hasEdgeConfiguration()) {
            edgeConfigurationHandler.setOrUpdateCustomerId(downlinkMsg.getEdgeConfiguration());
        }
    }

    private void onEdgeUpdate(EdgeConfiguration edgeConfiguration) {
        try {
            cancelReconnect();
            eventPublisher.publishEvent(InterruptSendUplinkEvent.INSTANCE);
            initAndUpdateEdgeSettings(edgeConfiguration);
        } catch (Exception e) {
            log.error("Can't process edge configuration message [{}]", edgeConfiguration, e);
            rearmReconnectPreservingBackoff(e);
        } finally {
            edgeInfo.setInitInProgress(false);
        }
    }

    private void initAndUpdateEdgeSettings(EdgeConfiguration edgeConfiguration) throws Exception {
        EdgeSettings edgeSettings = edgeConfigurationHandler.initAndUpdateEdgeSettings(edgeConfiguration);
        if (edgeSettings == null) {
            return;
        }
        if (edgeInfo.isPerformInitialSyncRequired()) {
            log.trace("Sending sync request, fullSyncRequired {}", edgeSettings.isFullSyncRequired());
            requestSyncToCloud(edgeSettings.isFullSyncRequired());
        }
        edgeInfo.setInitialized(true);
        edgeInfo.setOfflineInitialized(true);
    }

    private void onUplinkResponse(UplinkResponseMsg msg) {
        try {
            if (edgeInfo.isSendingInProgress()) {
                if (msg.getSuccess()) {
                    statsCounterService.recordEvent(CloudStatsKey.UPLINK_MSGS_PUSHED, edgeInfo.getTenantId(), 1);
                    pendingMsgs.markAsProcessed(msg.getUplinkMsgId());
                    log.debug("uplink msg has been processed successfully! {}", msg);
                } else {
                    statsCounterService.recordEvent(CloudStatsKey.UPLINK_MSGS_TMP_FAILED, edgeInfo.getTenantId(), 1);
                    pendingMsgs.countDown();
                    if (msg.getErrorMsg().contains(RATE_LIMIT_REACHED)) {
                        log.warn("uplink msg processing failed! {}", RATE_LIMIT_REACHED);
                        edgeInfo.setRateLimitViolated(true);
                    } else {
                        log.error("uplink msg processing failed! Error msg: {}", msg.getErrorMsg());
                    }
                }
            }
        } catch (Exception e) {
            log.error("Can't process uplink msg response [{}]", msg, e);
        }
    }

    private void launchCloudEventsProcessing() {
        eventPublisher.publishEvent(GrpcConnectionEstablishedEvent.INSTANCE);
    }

    private void onDestroy() {
        eventPublisher.publishEvent(StopCloudEventProcessingEvent.INSTANCE);
        destroy();
    }

    private boolean validateRoutingKeyAndSecret() {
        if (StringUtils.isBlank(edgeInfo.getRoutingKey()) || StringUtils.isBlank(edgeInfo.getRoutingSecret())) {
            if (shutdownExecutor != null) {
                // Already complaining from a previous call - a PartitionChangeEvent re-enters this path on
                // every event, and a second executor would only duplicate the message every 10 seconds.
                return false;
            }
            shutdownExecutor = Executors.newSingleThreadScheduledExecutor(SconnectThreadFactory.forName("cloud-manager-shutdown"));
            shutdownExecutor.scheduleAtFixedRate(() -> log.error(
                    "Routing Key and Routing Secret must be provided! " +
                            "Please configure Routing Key and Routing Secret in the sc-edge.yml file " +
                            "or add CLOUD_ROUTING_KEY and CLOUD_ROUTING_SECRET variable to the sc-edge.conf file. " +
                            "SConnect Edge is not going to connect to cloud!"), 0, 10, TimeUnit.SECONDS);
            return false;
        }
        return true;
    }

    private void requestSyncToCloud(boolean fullSyncRequired) {
        edgeRpcClient.sendSyncRequestMsg(fullSyncRequired);
        edgeInfo.setSyncInProgress(true);
    }

    private boolean isSystemTenantPartitionMine() {
        return partitionService.resolve(ServiceType.SC_CORE, TenantId.SYS_TENANT_ID, TenantId.SYS_TENANT_ID).isMyPartition();
    }
}
