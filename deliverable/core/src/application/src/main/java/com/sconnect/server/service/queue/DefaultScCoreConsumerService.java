// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.queue;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.ListeningExecutorService;
import com.google.common.util.concurrent.MoreExecutors;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.DonAsynchron;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.common.data.JavaSerDesUtil;
import com.sconnect.server.common.data.alarm.AlarmInfo;
import com.sconnect.server.common.data.edgequery.ToCoreEdgeQueryMsg;
import com.sconnect.server.common.data.event.ErrorEvent;
import com.sconnect.server.common.data.event.Event;
import com.sconnect.server.common.data.event.LifecycleEvent;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.NotificationRequestId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.notification.rule.trigger.NotificationRuleTrigger;
import com.sconnect.server.common.data.queue.QueueConfig;
import com.sconnect.server.common.data.rpc.RpcError;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.edgequery.EdgeQueryService;
import com.sconnect.server.common.msg.notification.NotificationRuleProcessor;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.rpc.FromDeviceRpcResponse;
import com.sconnect.server.common.msg.rpc.ToDeviceRpcRequestActorMsg;
import com.sconnect.server.common.stats.StatsFactory;
import com.sconnect.server.common.util.KvProtoUtil;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.dao.menu.CustomMenuCacheKey;
import com.sconnect.server.dao.ota.OtaPackageStateService;
import com.sconnect.server.dao.resource.ImageCacheKey;
import com.sconnect.server.dao.resource.ScResourceDataCache;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.dao.translation.TranslationCacheKey;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.DeviceStateServiceMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.ErrorEventProto;
import com.sconnect.server.gen.transport.TransportProtos.FromDeviceRPCResponseProto;
import com.sconnect.server.gen.transport.TransportProtos.IntegrationDownlinkMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.IntegrationValidationResponseProto;
import com.sconnect.server.gen.transport.TransportProtos.LifecycleEventProto;
import com.sconnect.server.gen.transport.TransportProtos.LocalSubscriptionServiceMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.RestApiCallResponseMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.SchedulerServiceMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.SubscriptionMgrMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.ScAlarmDeleteProto;
import com.sconnect.server.gen.transport.TransportProtos.ScAlarmUpdateProto;
import com.sconnect.server.gen.transport.TransportProtos.ScAttributeDeleteProto;
import com.sconnect.server.gen.transport.TransportProtos.ScAttributeUpdateProto;
import com.sconnect.server.gen.transport.TransportProtos.ScEntitySubEventProto;
import com.sconnect.server.gen.transport.TransportProtos.ScTimeSeriesDeleteProto;
import com.sconnect.server.gen.transport.TransportProtos.ScTimeSeriesUpdateProto;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToOtaPackageStateServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToUsageStatsServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.TransportToDeviceActorMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.MainQueueConsumerManager;
import com.sconnect.server.queue.common.consumer.QueueConsumerManager;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.QueueKey;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;
import com.sconnect.server.queue.provider.ScCoreQueueFactory;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.queue.util.ScPackCallback;
import com.sconnect.server.queue.util.ScPackProcessingContext;
import com.sconnect.server.service.apiusage.ScApiUsageStateService;
import com.sconnect.server.service.custommenu.ScCustomMenuService;
import com.sconnect.server.service.integration.IntegrationManagerService;
import com.sconnect.server.service.integration.ScCoreIntegrationApiService;
import com.sconnect.server.service.integration.ScIntegrationDownlinkService;
import com.sconnect.server.service.log.LogStreamDispatcher;
import com.sconnect.server.service.notification.NotificationSchedulerService;
import com.sconnect.server.service.profile.ScAssetProfileCache;
import com.sconnect.server.service.profile.ScDeviceProfileCache;
import com.sconnect.server.service.queue.processing.AbstractConsumerService;
import com.sconnect.server.service.queue.processing.IdMsgPair;
import com.sconnect.server.service.resource.ScImageService;
import com.sconnect.server.service.rpc.ScCoreDeviceRpcService;
import com.sconnect.server.service.ruleengine.RuleEngineCallService;
import com.sconnect.server.service.scheduler.SchedulerService;
import com.sconnect.server.service.security.auth.jwt.settings.JwtSettingsService;
import com.sconnect.server.service.state.DeviceStateService;
import com.sconnect.server.service.subscription.SubscriptionManagerService;
import com.sconnect.server.service.subscription.ScLocalSubscriptionService;
import com.sconnect.server.service.subscription.ScSubscriptionUtils;
import com.sconnect.server.service.sync.versioncontrol.GitVersionControlQueueService;
import com.sconnect.server.service.translation.ScCustomTranslationService;
import com.sconnect.server.service.transport.msg.TransportToDeviceActorMsgWrapper;
import com.sconnect.server.service.ws.notification.sub.NotificationRequestUpdate;
import com.sconnect.server.service.ws.notification.sub.NotificationUpdate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Service
@Slf4j
@ScCoreComponent
public class DefaultScCoreConsumerService extends AbstractConsumerService<ToCoreNotificationMsg> implements ScCoreConsumerService {

    @Value("${queue.core.poll-interval}")
    private long pollInterval;
    @Value("${queue.core.pack-processing-timeout}")
    private long packProcessingTimeout;
    @Value("${queue.core.consumer-per-partition:true}")
    private boolean consumerPerPartition;
    @Value("${queue.core.stats.enabled:false}")
    private boolean statsEnabled;

    @Value("${queue.core.ota.pack-interval-ms:60000}")
    private long firmwarePackInterval;
    @Value("${queue.core.ota.pack-size:100}")
    private int firmwarePackSize;

    private final DeviceStateService stateService;
    private final SchedulerService schedulerService;
    private final ScLocalSubscriptionService localSubscriptionService;
    private final SubscriptionManagerService subscriptionManagerService;
    private final ScCoreDeviceRpcService scCoreDeviceRpcService;
    private final ScIntegrationDownlinkService downlinkService;
    private final IntegrationManagerService integrationManagerService;
    private final RuleEngineCallService ruleEngineCallService;
    private final OtaPackageStateService firmwareStateService;
    private final GitVersionControlQueueService vcQueueService;
    private final ScCoreIntegrationApiService scCoreIntegrationApiService;
    private final NotificationSchedulerService notificationSchedulerService;
    private final NotificationRuleProcessor notificationRuleProcessor;
    private final ScCoreQueueFactory queueFactory;
    private final ScImageService imageService;
    private final ScCustomTranslationService translationService;
    private final ScCustomMenuService customMenuService;
    private final EdgeQueryService edgeQueryService;
    private final LogStreamDispatcher logStreamDispatcher;
    private final SystemUpdateMsgHandler systemUpdateMsgHandler;
    private final ScCoreConsumerStats stats;

    private MainQueueConsumerManager<ScProtoQueueMsg<ToCoreMsg>, QueueConfig> mainConsumer;
    private QueueConsumerManager<ScProtoQueueMsg<ToUsageStatsServiceMsg>> usageStatsConsumer;
    private QueueConsumerManager<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> firmwareStatesConsumer;
    private QueueConsumerManager<ScProtoQueueMsg<ToCoreIntegrationMsg>> integrationApiConsumer;

    private volatile ListeningExecutorService deviceActivityEventsExecutor;

    public DefaultScCoreConsumerService(ScCoreQueueFactory scCoreQueueFactory, ActorSystemContext actorContext,
                                        DeviceStateService stateService, SchedulerService schedulerService, ScLocalSubscriptionService localSubscriptionService,
                                        SubscriptionManagerService subscriptionManagerService,
                                        ScCoreDeviceRpcService scCoreDeviceRpcService,
                                        ScIntegrationDownlinkService downlinkService, IntegrationManagerService integrationManagerService,
                                        RuleEngineCallService ruleEngineCallService, StatsFactory statsFactory, ScDeviceProfileCache deviceProfileCache,
                                        ScAssetProfileCache assetProfileCache,
                                        ScApiUsageStateService apiUsageStateService,
                                        ScTenantProfileCache tenantProfileCache,
                                        OtaPackageStateService firmwareStateService,
                                        GitVersionControlQueueService vcQueueService,
                                        ScCoreIntegrationApiService scCoreIntegrationApiService,
                                        PartitionService partitionService,
                                        ApplicationEventPublisher eventPublisher,
                                        JwtSettingsService jwtSettingsService,
                                        NotificationSchedulerService notificationSchedulerService,
                                        NotificationRuleProcessor notificationRuleProcessor,
                                        ScImageService imageService,
                                        ScResourceDataCache scResourceDataCache,
                                        ScCustomTranslationService translationService,
                                        ScCustomMenuService customMenuService,
                                        EdgeQueryService edgeQueryService,
                                        LogStreamDispatcher logStreamDispatcher,
                                        SystemUpdateMsgHandler systemUpdateMsgHandler) {
        super(actorContext, tenantProfileCache, deviceProfileCache, assetProfileCache, scResourceDataCache, apiUsageStateService, partitionService,
                eventPublisher, jwtSettingsService);
        this.stateService = stateService;
        this.schedulerService = schedulerService;
        this.localSubscriptionService = localSubscriptionService;
        this.subscriptionManagerService = subscriptionManagerService;
        this.scCoreDeviceRpcService = scCoreDeviceRpcService;
        this.downlinkService = downlinkService;
        this.integrationManagerService = integrationManagerService;
        this.ruleEngineCallService = ruleEngineCallService;
        this.stats = new ScCoreConsumerStats(statsFactory);
        this.firmwareStateService = firmwareStateService;
        this.vcQueueService = vcQueueService;
        this.scCoreIntegrationApiService = scCoreIntegrationApiService;
        this.notificationSchedulerService = notificationSchedulerService;
        this.notificationRuleProcessor = notificationRuleProcessor;
        this.imageService = imageService;
        this.translationService = translationService;
        this.customMenuService = customMenuService;
        this.queueFactory = scCoreQueueFactory;
        this.edgeQueryService = edgeQueryService;
        this.logStreamDispatcher = logStreamDispatcher;
        this.systemUpdateMsgHandler = systemUpdateMsgHandler;
    }

    @PostConstruct
    public void init() {
        super.init(ScServiceTypes.CORE);
        this.deviceActivityEventsExecutor = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor(SconnectThreadFactory.forName("sc-core-device-activity-events-executor")));

        this.mainConsumer = MainQueueConsumerManager.<ScProtoQueueMsg<ToCoreMsg>, QueueConfig>builder()
                .queueKey(new QueueKey(ServiceType.SC_CORE))
                .config(QueueConfig.of(consumerPerPartition, pollInterval))
                .msgPackProcessor(this::processMsgs)
                .consumerCreator((config, tpi) -> queueFactory.createToCoreMsgConsumer())
                .consumerExecutor(consumersExecutor)
                .scheduler(scheduler)
                .taskExecutor(mgmtExecutor)
                .build();
        this.usageStatsConsumer = QueueConsumerManager.<ScProtoQueueMsg<ToUsageStatsServiceMsg>>builder()
                .name("SConnect Usage Stats")
                .msgPackProcessor(this::processUsageStatsMsg)
                .pollInterval(pollInterval)
                .consumerCreator(queueFactory::createToUsageStatsServiceMsgConsumer)
                .consumerExecutor(consumersExecutor)
                .threadPrefix("usage-stats")
                .build();
        this.firmwareStatesConsumer = QueueConsumerManager.<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>>builder()
                .name("SConnect Ota Package States")
                .msgPackProcessor(this::processFirmwareMsgs)
                .pollInterval(pollInterval)
                .consumerCreator(queueFactory::createToOtaPackageStateServiceMsgConsumer)
                .consumerExecutor(consumersExecutor)
                .threadPrefix("firmware")
                .build();
        this.integrationApiConsumer = QueueConsumerManager.<ScProtoQueueMsg<ToCoreIntegrationMsg>>builder()
                .name("SConnect Integration Api")
                .msgPackProcessor(this::processIntegrationMsgs)
                .pollInterval(pollInterval)
                .consumerCreator(queueFactory::createToCoreIntegrationMsgConsumer)
                .consumerExecutor(consumersExecutor)
                .threadPrefix("integration-api")
                .build();
    }

    @PreDestroy
    public void destroy() {
        super.destroy();
        if (deviceActivityEventsExecutor != null) {
            deviceActivityEventsExecutor.shutdownNow();
        }
    }

    @Override
    protected void startConsumers() {
        super.startConsumers();
        firmwareStatesConsumer.subscribe();
        firmwareStatesConsumer.launch();
        usageStatsConsumer.launch();
        integrationApiConsumer.launch();
    }

    @Override
    protected void onScApplicationEvent(PartitionChangeEvent event) {
        log.debug("Subscribing to partitions: {}", event.getCorePartitions());
        mainConsumer.update(event.getCorePartitions());
        usageStatsConsumer.subscribe(event.getCorePartitions()
                .stream()
                .map(tpi -> tpi.withTopic(usageStatsConsumer.getConsumer().getTopic()))
                .collect(Collectors.toSet()));
        integrationApiConsumer.subscribe(event.getCorePartitions().stream()
                .map(tpi -> tpi.withTopic(integrationApiConsumer.getConsumer().getTopic()))
                .collect(Collectors.toSet()));
    }

    private void processMsgs(List<ScProtoQueueMsg<ToCoreMsg>> msgs, ScQueueConsumer<ScProtoQueueMsg<ToCoreMsg>> consumer, Object consumerKey, QueueConfig config) throws Exception {
        List<IdMsgPair<ToCoreMsg>> orderedMsgList = msgs.stream().map(msg -> new IdMsgPair<>(UUID.randomUUID(), msg)).toList();
        ConcurrentMap<UUID, ScProtoQueueMsg<ToCoreMsg>> pendingMap = orderedMsgList.stream().collect(
                Collectors.toConcurrentMap(IdMsgPair::uuid, IdMsgPair::msg));
        CountDownLatch processingTimeoutLatch = new CountDownLatch(1);
        ScPackProcessingContext<ScProtoQueueMsg<ToCoreMsg>> ctx = new ScPackProcessingContext<>(
                processingTimeoutLatch, pendingMap, new ConcurrentHashMap<>());
        PendingMsgHolder<ToCoreMsg> pendingMsgHolder = new PendingMsgHolder<>();
        Future<?> packSubmitFuture = consumersExecutor.submit(() -> {
            orderedMsgList.forEach((element) -> {
                UUID id = element.uuid();
                ScProtoQueueMsg<ToCoreMsg> msg = element.msg();
                log.trace("[{}] Creating main callback for message: {}", id, msg.getValue());
                ScCallback callback = new ScPackCallback<>(id, ctx);
                try {
                    ToCoreMsg toCoreMsg = msg.getValue();
                    pendingMsgHolder.setMsg(toCoreMsg);
                    if (toCoreMsg.hasToSubscriptionMgrMsg()) {
                        log.trace("[{}] Forwarding message to subscription manager service {}", id, toCoreMsg.getToSubscriptionMgrMsg());
                        forwardToSubMgrService(toCoreMsg.getToSubscriptionMgrMsg(), callback);
                    } else if (toCoreMsg.hasToDeviceActorMsg()) {
                        log.trace("[{}] Forwarding message to device actor {}", id, toCoreMsg.getToDeviceActorMsg());
                        forwardToDeviceActor(toCoreMsg.getToDeviceActorMsg(), callback);
                    } else if (toCoreMsg.hasDeviceStateServiceMsg()) {
                        log.trace("[{}] Forwarding message to device state service {}", id, toCoreMsg.getDeviceStateServiceMsg());
                        forwardToStateService(toCoreMsg.getDeviceStateServiceMsg(), callback);
                    } else if (toCoreMsg.hasSchedulerServiceMsg()) {
                        log.trace("[{}] Forwarding message to scheduler service {}", id, toCoreMsg.getSchedulerServiceMsg());
                        forwardToSchedulerService(toCoreMsg.getSchedulerServiceMsg(), callback);
                    } else if (toCoreMsg.hasDeviceConnectMsg()) {
                        log.trace("[{}] Forwarding message to device state service {}", id, toCoreMsg.getDeviceConnectMsg());
                        forwardToStateService(toCoreMsg.getDeviceConnectMsg(), callback);
                    } else if (toCoreMsg.hasDeviceActivityMsg()) {
                        log.trace("[{}] Forwarding message to device state service {}", id, toCoreMsg.getDeviceActivityMsg());
                        forwardToStateService(toCoreMsg.getDeviceActivityMsg(), callback);
                    } else if (toCoreMsg.hasDeviceDisconnectMsg()) {
                        log.trace("[{}] Forwarding message to device state service {}", id, toCoreMsg.getDeviceDisconnectMsg());
                        forwardToStateService(toCoreMsg.getDeviceDisconnectMsg(), callback);
                    } else if (toCoreMsg.hasDeviceInactivityMsg()) {
                        log.trace("[{}] Forwarding message to device state service {}", id, toCoreMsg.getDeviceInactivityMsg());
                        forwardToStateService(toCoreMsg.getDeviceInactivityMsg(), callback);
                    } else if (toCoreMsg.hasDeviceInactivityTimeoutUpdateMsg()) {
                        log.trace("[{}] Forwarding message to device state service {}", id, toCoreMsg.getDeviceInactivityTimeoutUpdateMsg());
                        forwardToStateService(toCoreMsg.getDeviceInactivityTimeoutUpdateMsg(), callback);
                    } else if (toCoreMsg.hasToDeviceActorNotification()) {
                        ScActorMsg actorMsg = ProtoUtils.fromProto(toCoreMsg.getToDeviceActorNotification());
                        if (actorMsg != null) {
                            if (actorMsg.getMsgType().equals(MsgType.DEVICE_RPC_REQUEST_TO_DEVICE_ACTOR_MSG)) {
                                scCoreDeviceRpcService.forwardRpcRequestToDeviceActor((ToDeviceRpcRequestActorMsg) actorMsg);
                            } else {
                                log.trace("[{}] Forwarding message to App Actor {}", id, actorMsg);
                                actorContext.tell(actorMsg);
                            }
                        }
                        callback.onSuccess();
                    } else if (toCoreMsg.hasNotificationSchedulerServiceMsg()) {
                        TransportProtos.NotificationSchedulerServiceMsg notificationSchedulerServiceMsg = toCoreMsg.getNotificationSchedulerServiceMsg();
                        log.trace("[{}] Forwarding message to notification scheduler service {}", id, toCoreMsg.getNotificationSchedulerServiceMsg());
                        forwardToNotificationSchedulerService(notificationSchedulerServiceMsg, callback);
                    } else if (toCoreMsg.hasErrorEventMsg()) {
                        forwardToEventService(toCoreMsg.getErrorEventMsg(), callback);
                    } else if (toCoreMsg.hasLifecycleEventMsg()) {
                        forwardToEventService(toCoreMsg.getLifecycleEventMsg(), callback);
                    } else {
                        log.warn("[{}] No rule how to forward message from main consumer for message: {}", id, toCoreMsg);
                    }
                } catch (Throwable e) {
                    log.warn("[{}] Failed to process message: {}", id, msg, e);
                    callback.onFailure(e);
                }
            });
        });
        if (!processingTimeoutLatch.await(packProcessingTimeout, TimeUnit.MILLISECONDS)) {
            if (!packSubmitFuture.isDone()) {
                packSubmitFuture.cancel(true);
                log.info("Timeout to process message: {}", pendingMsgHolder.getMsg());
            }
            if (log.isDebugEnabled()) {
                ctx.getAckMap().forEach((id, msg) -> log.debug("[{}] Timeout to process message: {}", id, msg.getValue()));
            }
            ctx.getFailedMap().forEach((id, msg) -> log.warn("[{}] Failed to process message: {}", id, msg.getValue()));
        }
        consumer.commit();
    }

    @Override
    protected ServiceType getServiceType() {
        return ServiceType.SC_CORE;
    }

    @Override
    protected long getNotificationPollDuration() {
        return pollInterval;
    }

    @Override
    protected long getNotificationPackProcessingTimeout() {
        return packProcessingTimeout;
    }

    @Override
    protected int getMgmtThreadPoolSize() {
        return Math.max(Runtime.getRuntime().availableProcessors(), 4);
    }

    @Override
    protected ScQueueConsumer<ScProtoQueueMsg<ToCoreNotificationMsg>> createNotificationsConsumer() {
        return queueFactory.createToCoreNotificationsMsgConsumer();
    }

    @Override
    protected void handleNotification(UUID id, ScProtoQueueMsg<ToCoreNotificationMsg> msg, ScCallback callback) {
        ToCoreNotificationMsg toCoreNotification = msg.getValue();
        if (toCoreNotification.hasToLocalSubscriptionServiceMsg()) {
            log.trace("[{}] Forwarding message to local subscription service {}", id, toCoreNotification.getToLocalSubscriptionServiceMsg());
            forwardToLocalSubMgrService(toCoreNotification.getToLocalSubscriptionServiceMsg(), callback);
        } else if (toCoreNotification.hasCoreStartupMsg()) {
            log.trace("[{}] Forwarding message to local subscription service {}", id, toCoreNotification.getCoreStartupMsg());
            forwardCoreStartupMsg(toCoreNotification.getCoreStartupMsg(), callback);
        } else if (toCoreNotification.hasFromDeviceRpcResponse()) {
            log.trace("[{}] Forwarding message to RPC service {}", id, toCoreNotification.getFromDeviceRpcResponse());
            forwardToCoreRpcService(toCoreNotification.getFromDeviceRpcResponse(), callback);
        } else if (toCoreNotification.hasIntegrationDownlinkMsg()) {
            log.trace("[{}] Forwarding message to Integration service {}", id, toCoreNotification.getIntegrationDownlinkMsg());
            forwardToDownlinkService(toCoreNotification.getIntegrationDownlinkMsg(), callback);
        } else if (toCoreNotification.hasIntegrationValidationResponseMsg()) {
            log.trace("[{}] Forwarding message to Integration service {}", id, toCoreNotification.getIntegrationValidationResponseMsg());
            forwardToIntegrationManagerService(toCoreNotification.getIntegrationValidationResponseMsg(), callback);
        } else if (toCoreNotification.hasRestApiCallResponseMsg()) {
            log.trace("[{}] Forwarding message to RuleEngineCallService service {}", id, toCoreNotification.getRestApiCallResponseMsg());
            forwardToRuleEngineCallService(toCoreNotification.getRestApiCallResponseMsg(), callback);
        } else if (toCoreNotification.hasComponentLifecycle()) {
            handleComponentLifecycleMsg(id, ProtoUtils.fromProto(toCoreNotification.getComponentLifecycle()));
            callback.onSuccess();
        } else if (toCoreNotification.getQueueUpdateMsgsCount() > 0) {
            partitionService.updateQueues(toCoreNotification.getQueueUpdateMsgsList());
            callback.onSuccess();
        } else if (toCoreNotification.getQueueDeleteMsgsCount() > 0) {
            partitionService.removeQueues(toCoreNotification.getQueueDeleteMsgsList());
            callback.onSuccess();
        } else if (toCoreNotification.hasVcResponseMsg()) {
            vcQueueService.processResponse(toCoreNotification.getVcResponseMsg());
            callback.onSuccess();
        } else if (toCoreNotification.hasToSubscriptionMgrMsg()) {
            forwardToSubMgrService(toCoreNotification.getToSubscriptionMgrMsg(), callback);
        } else if (toCoreNotification.hasNotificationRuleProcessorMsg()) {
            NotificationRuleTrigger notificationRuleTrigger =
                    JavaSerDesUtil.decode(toCoreNotification.getNotificationRuleProcessorMsg().getTrigger().toByteArray());
            notificationRuleProcessor.process(notificationRuleTrigger);
            callback.onSuccess();
        } else if (toCoreNotification.hasResourceCacheInvalidateMsg()) {
            forwardToResourceService(toCoreNotification.getResourceCacheInvalidateMsg(), callback);
        } else if (toCoreNotification.hasTranslationCacheInvalidateMsg()) {
            forwardToTranslationService(toCoreNotification.getTranslationCacheInvalidateMsg(), callback);
        } else if (toCoreNotification.hasCustomMenuCacheInvalidateMsg()) {
            forwardToCustomMenuService(toCoreNotification.getCustomMenuCacheInvalidateMsg(), callback);
        } else if (toCoreNotification.hasToEdgeQueryCoreServiceMsg()) {
            edgeQueryService.processSystemMsg(JacksonUtil.fromBytes(toCoreNotification.getToEdgeQueryCoreServiceMsg().getValue().toByteArray(), ToCoreEdgeQueryMsg.class));
            callback.onSuccess();
        } else if (toCoreNotification.hasSystemUpdateMsg()) {
            // Must stay ahead of the trailing else, which would ack the signal and drop it; pinned by SystemUpdateMsgHandlingTest.
            systemUpdateMsgHandler.handle(toCoreNotification.getSystemUpdateMsg(), callback);
        } else {
            // Ack rather than let the pack time out. An unrecognised notification is what a node one version
            // behind sees, and 2 s of stalled notifications per pack is a real cost to pay for silence.
            log.trace("Received notification with missing handler");
            callback.onSuccess();
        }
        if (statsEnabled) {
            stats.log(toCoreNotification);
        }
    }

    private void processUsageStatsMsg(List<ScProtoQueueMsg<ToUsageStatsServiceMsg>> msgs, ScQueueConsumer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> consumer) throws Exception {
        ConcurrentMap<UUID, ScProtoQueueMsg<ToUsageStatsServiceMsg>> pendingMap = msgs.stream().collect(
                Collectors.toConcurrentMap(s -> UUID.randomUUID(), Function.identity()));
        CountDownLatch processingTimeoutLatch = new CountDownLatch(1);
        ScPackProcessingContext<ScProtoQueueMsg<ToUsageStatsServiceMsg>> ctx = new ScPackProcessingContext<>(
                processingTimeoutLatch, pendingMap, new ConcurrentHashMap<>());
        pendingMap.forEach((id, msg) -> {
            log.trace("[{}] Creating usage stats callback for message: {}", id, msg.getValue());
            ScCallback callback = new ScPackCallback<>(id, ctx);
            try {
                handleUsageStats(msg, callback);
            } catch (Throwable e) {
                log.warn("[{}] Failed to process usage stats: {}", id, msg, e);
                callback.onFailure(e);
            }
        });
        if (!processingTimeoutLatch.await(getNotificationPackProcessingTimeout(), TimeUnit.MILLISECONDS)) {
            ctx.getAckMap().forEach((id, msg) -> log.warn("[{}] Timeout to process usage stats: {}", id, msg.getValue()));
            ctx.getFailedMap().forEach((id, msg) -> log.warn("[{}] Failed to process usage stats: {}", id, msg.getValue()));
        }
        consumer.commit();

    }

    private void processFirmwareMsgs(List<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> msgs, ScQueueConsumer<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> consumer) {
        long maxProcessingTimeoutPerRecord = firmwarePackInterval / firmwarePackSize;
        long timeToSleep = maxProcessingTimeoutPerRecord;
        for (ScProtoQueueMsg<ToOtaPackageStateServiceMsg> msg : msgs) {
            try {
                long startTime = System.currentTimeMillis();
                boolean isSuccessUpdate = handleOtaPackageUpdates(msg);
                long endTime = System.currentTimeMillis();
                long spentTime = endTime - startTime;
                timeToSleep = timeToSleep - spentTime;
                if (isSuccessUpdate) {
                    if (timeToSleep > 0) {
                        log.debug("Spent time per record is: [{}]!", spentTime);
                        Thread.sleep(timeToSleep);
                        timeToSleep = 0;
                    }
                    timeToSleep += maxProcessingTimeoutPerRecord;
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable e) {
                log.warn("Failed to process firmware update msg: {}", msg, e);
            }
        }
        consumer.commit();
    }

    private void processIntegrationMsgs(List<ScProtoQueueMsg<ToCoreIntegrationMsg>> msgs, ScQueueConsumer<ScProtoQueueMsg<ToCoreIntegrationMsg>> consumer) {
        try {
            scCoreIntegrationApiService.handle(msgs, ScCallback.EMPTY);
        } catch (Throwable t) {
            log.warn("Failed to process integration msgs batch", t); // likely never happens but to be sure
        }

        consumer.commit();
    }

    private void handleUsageStats(ScProtoQueueMsg<ToUsageStatsServiceMsg> msg, ScCallback callback) {
        apiUsageStateService.process(msg, callback);
    }

    private boolean handleOtaPackageUpdates(ScProtoQueueMsg<ToOtaPackageStateServiceMsg> msg) {
        return firmwareStateService.process(msg.getValue());
    }

    void forwardToCoreRpcService(FromDeviceRPCResponseProto proto, ScCallback callback) {
        RpcError error = RpcError.fromProtoErrorCode(proto.getError());
        FromDeviceRpcResponse response = new FromDeviceRpcResponse(new UUID(proto.getRequestIdMSB(), proto.getRequestIdLSB())
                , proto.hasResponse() ? proto.getResponse() : null, error);
        scCoreDeviceRpcService.processRpcResponseFromRuleEngine(response);
        callback.onSuccess();
    }

    @Scheduled(fixedDelayString = "${queue.core.stats.print-interval-ms}")
    public void printStats() {
        if (statsEnabled) {
            stats.printStats();
            stats.reset();
        }
    }

    private void forwardToLocalSubMgrService(LocalSubscriptionServiceMsgProto msg, ScCallback callback) {
        if (msg.hasSubEventCallback()) {
            localSubscriptionService.onSubEventCallback(msg.getSubEventCallback(), callback);
        } else if (msg.hasTsUpdate()) {
            localSubscriptionService.onTimeSeriesUpdate(msg.getTsUpdate(), callback);
        } else if (msg.hasAttrUpdate()) {
            localSubscriptionService.onAttributesUpdate(msg.getAttrUpdate(), callback);
        } else if (msg.hasAlarmUpdate()) {
            localSubscriptionService.onAlarmUpdate(msg.getAlarmUpdate(), callback);
        } else if (msg.hasNotificationsUpdate()) {
            localSubscriptionService.onNotificationUpdate(msg.getNotificationsUpdate(), callback);
        } else if (msg.hasLogUpdate()) {
            logStreamDispatcher.onWatermark(msg.getLogUpdate(), callback);
        } else if (msg.hasSubUpdate() || msg.hasAlarmSubUpdate() || msg.hasNotificationsSubUpdate()) {
            //OLD CODE -> Do NOTHING.
            callback.onSuccess();
        } else {
            throwNotHandled(msg, callback);
        }
    }

    private void forwardCoreStartupMsg(TransportProtos.CoreStartupMsg coreStartupMsg, ScCallback callback) {
        log.info("[{}] Processing core startup with partitions: {}", coreStartupMsg.getServiceId(), coreStartupMsg.getPartitionsList());
        localSubscriptionService.onCoreStartupMsg(coreStartupMsg);
        callback.onSuccess();
    }

    private void forwardToResourceService(TransportProtos.ResourceCacheInvalidateMsg msg, ScCallback callback) {
        var tenantId = TenantId.fromUUID(new UUID(msg.getTenantIdMSB(), msg.getTenantIdLSB()));
        msg.getKeysList().stream().map(cacheKeyProto -> {
            if (cacheKeyProto.hasResourceKey()) {
                return ImageCacheKey.forImage(tenantId, cacheKeyProto.getResourceKey());
            } else {
                return ImageCacheKey.forPublicImage(cacheKeyProto.getPublicResourceKey());
            }
        }).forEach(imageService::evictETags);
        callback.onSuccess();
    }

    private void forwardToTranslationService(TransportProtos.TranslationCacheInvalidateMsg msg, ScCallback callback) {
        var tenantId = new TenantId(new UUID(msg.getTenantIdMSB(), msg.getTenantIdLSB()));
        translationService.evictETags(TranslationCacheKey.forTenant(tenantId));
        callback.onSuccess();
    }

    private void forwardToCustomMenuService(TransportProtos.CustomMenuCacheInvalidateMsg msg, ScCallback callback) {
        var tenantId = new TenantId(new UUID(msg.getTenantIdMSB(), msg.getTenantIdLSB()));
        var customer = msg.getCustomerIdMSB() > 0 ? new CustomerId(new UUID(msg.getCustomerIdMSB(), msg.getCustomerIdLSB())) : null;
        var userId = msg.getUserIdMSB() > 0 ? new UserId(new UUID(msg.getUserIdMSB(), msg.getUserIdLSB())) : null;
        customMenuService.evictETags(CustomMenuCacheKey.forUser(tenantId, customer, userId));
        callback.onSuccess();
    }

    private void forwardToSubMgrService(SubscriptionMgrMsgProto msg, ScCallback callback) {
        if (msg.hasSubEvent()) {
            ScEntitySubEventProto subEvent = msg.getSubEvent();
            subscriptionManagerService.onSubEvent(subEvent.getServiceId(), ScSubscriptionUtils.fromProto(subEvent), callback);
        } else if (msg.hasTelemetrySub()) {
            callback.onSuccess();
            // Deprecated, for removal; Left intentionally to avoid throwNotHandled
        } else if (msg.hasAlarmSub()) {
            callback.onSuccess();
            // Deprecated, for removal; Left intentionally to avoid throwNotHandled
        } else if (msg.hasNotificationsSub()) {
            callback.onSuccess();
            // Deprecated, for removal; Left intentionally to avoid throwNotHandled
        } else if (msg.hasNotificationsCountSub()) {
            callback.onSuccess();
            // Deprecated, for removal; Left intentionally to avoid throwNotHandled
        } else if (msg.hasSubClose()) {
            callback.onSuccess();
            // Deprecated, for removal; Left intentionally to avoid throwNotHandled
        } else if (msg.hasTsUpdate()) {
            ScTimeSeriesUpdateProto proto = msg.getTsUpdate();
            long tenantIdMSB = proto.getTenantIdMSB();
            long tenantIdLSB = proto.getTenantIdLSB();
            subscriptionManagerService.onTimeSeriesUpdate(
                    toTenantId(tenantIdMSB, tenantIdLSB),
                    ScSubscriptionUtils.toEntityId(proto.getEntityType(), proto.getEntityIdMSB(), proto.getEntityIdLSB()),
                    KvProtoUtil.fromTsKvProtoList(proto.getDataList()), callback);
        } else if (msg.hasAttrUpdate()) {
            ScAttributeUpdateProto proto = msg.getAttrUpdate();
            subscriptionManagerService.onAttributesUpdate(
                    toTenantId(proto.getTenantIdMSB(), proto.getTenantIdLSB()),
                    ScSubscriptionUtils.toEntityId(proto.getEntityType(), proto.getEntityIdMSB(), proto.getEntityIdLSB()),
                    proto.getScope(), KvProtoUtil.toAttributeKvList(proto.getDataList()), callback);
        } else if (msg.hasAttrDelete()) {
            ScAttributeDeleteProto proto = msg.getAttrDelete();
            subscriptionManagerService.onAttributesDelete(
                    toTenantId(proto.getTenantIdMSB(), proto.getTenantIdLSB()),
                    ScSubscriptionUtils.toEntityId(proto.getEntityType(), proto.getEntityIdMSB(), proto.getEntityIdLSB()),
                    proto.getScope(), proto.getKeysList(), callback);
        } else if (msg.hasTsDelete()) {
            ScTimeSeriesDeleteProto proto = msg.getTsDelete();
            subscriptionManagerService.onTimeSeriesDelete(
                    toTenantId(proto.getTenantIdMSB(), proto.getTenantIdLSB()),
                    ScSubscriptionUtils.toEntityId(proto.getEntityType(), proto.getEntityIdMSB(), proto.getEntityIdLSB()),
                    proto.getKeysList(), callback);
        } else if (msg.hasAlarmUpdate()) {
            ScAlarmUpdateProto proto = msg.getAlarmUpdate();
            subscriptionManagerService.onAlarmUpdate(
                    toTenantId(proto.getTenantIdMSB(), proto.getTenantIdLSB()),
                    ScSubscriptionUtils.toEntityId(proto.getEntityType(), proto.getEntityIdMSB(), proto.getEntityIdLSB()),
                    JacksonUtil.fromString(proto.getAlarm(), AlarmInfo.class),
                    callback);
        } else if (msg.hasAlarmDelete()) {
            ScAlarmDeleteProto proto = msg.getAlarmDelete();
            subscriptionManagerService.onAlarmDeleted(
                    toTenantId(proto.getTenantIdMSB(), proto.getTenantIdLSB()),
                    ScSubscriptionUtils.toEntityId(proto.getEntityType(), proto.getEntityIdMSB(), proto.getEntityIdLSB()),
                    JacksonUtil.fromString(proto.getAlarm(), AlarmInfo.class), callback);
        } else if (msg.hasNotificationUpdate()) {
            TransportProtos.NotificationUpdateProto updateProto = msg.getNotificationUpdate();
            TenantId tenantId = toTenantId(updateProto.getTenantIdMSB(), updateProto.getTenantIdLSB());
            UserId recipientId = new UserId(new UUID(updateProto.getRecipientIdMSB(), updateProto.getRecipientIdLSB()));
            NotificationUpdate update = JacksonUtil.fromString(updateProto.getUpdate(), NotificationUpdate.class);
            subscriptionManagerService.onNotificationUpdate(tenantId, recipientId, update, callback);
        } else if (msg.hasNotificationRequestUpdate()) {
            TransportProtos.NotificationRequestUpdateProto updateProto = msg.getNotificationRequestUpdate();
            TenantId tenantId = toTenantId(updateProto.getTenantIdMSB(), updateProto.getTenantIdLSB());
            NotificationRequestUpdate update = JacksonUtil.fromString(updateProto.getUpdate(), NotificationRequestUpdate.class);
            localSubscriptionService.onNotificationRequestUpdate(tenantId, update, callback);
        } else if (msg.hasLogUpdate()) {
            TransportProtos.ScLogStreamUpdateProto proto = msg.getLogUpdate();
            subscriptionManagerService.onLogStreamUpdate(
                    toTenantId(proto.getTenantIdMSB(), proto.getTenantIdLSB()),
                    ScSubscriptionUtils.toEntityId(proto.getEntityType(), proto.getEntityIdMSB(), proto.getEntityIdLSB()),
                    proto.getLatestSeq(), callback);
        } else {
            throwNotHandled(msg, callback);
        }
        if (statsEnabled) {
            stats.log(msg);
        }
    }

    void forwardToStateService(DeviceStateServiceMsgProto deviceStateServiceMsg, ScCallback callback) {
        if (statsEnabled) {
            stats.log(deviceStateServiceMsg);
        }
        stateService.onQueueMsg(deviceStateServiceMsg, callback);
    }

    void forwardToStateService(TransportProtos.DeviceConnectProto deviceConnectMsg, ScCallback callback) {
        if (statsEnabled) {
            stats.log(deviceConnectMsg);
        }
        var tenantId = toTenantId(deviceConnectMsg.getTenantIdMSB(), deviceConnectMsg.getTenantIdLSB());
        var deviceId = new DeviceId(new UUID(deviceConnectMsg.getDeviceIdMSB(), deviceConnectMsg.getDeviceIdLSB()));
        ListenableFuture<?> future = deviceActivityEventsExecutor.submit(() -> stateService.onDeviceConnect(tenantId, deviceId, deviceConnectMsg.getLastConnectTime()));
        DonAsynchron.withCallback(future,
                __ -> callback.onSuccess(),
                t -> {
                    log.warn("[{}] Failed to process device connect message for device [{}]", tenantId.getId(), deviceId.getId(), t);
                    callback.onFailure(t);
                });
    }

    void forwardToStateService(TransportProtos.DeviceActivityProto deviceActivityMsg, ScCallback callback) {
        if (statsEnabled) {
            stats.log(deviceActivityMsg);
        }
        var tenantId = toTenantId(deviceActivityMsg.getTenantIdMSB(), deviceActivityMsg.getTenantIdLSB());
        var deviceId = new DeviceId(new UUID(deviceActivityMsg.getDeviceIdMSB(), deviceActivityMsg.getDeviceIdLSB()));
        ListenableFuture<?> future = deviceActivityEventsExecutor.submit(() -> stateService.onDeviceActivity(tenantId, deviceId, deviceActivityMsg.getLastActivityTime()));
        DonAsynchron.withCallback(future,
                __ -> callback.onSuccess(),
                t -> {
                    log.warn("[{}] Failed to process device activity message for device [{}]", tenantId.getId(), deviceId.getId(), t);
                    callback.onFailure(new RuntimeException("Failed to update device activity for device [" + deviceId.getId() + "]!", t));
                });
    }

    void forwardToStateService(TransportProtos.DeviceDisconnectProto deviceDisconnectMsg, ScCallback callback) {
        if (statsEnabled) {
            stats.log(deviceDisconnectMsg);
        }
        var tenantId = toTenantId(deviceDisconnectMsg.getTenantIdMSB(), deviceDisconnectMsg.getTenantIdLSB());
        var deviceId = new DeviceId(new UUID(deviceDisconnectMsg.getDeviceIdMSB(), deviceDisconnectMsg.getDeviceIdLSB()));
        ListenableFuture<?> future = deviceActivityEventsExecutor.submit(() -> stateService.onDeviceDisconnect(tenantId, deviceId, deviceDisconnectMsg.getLastDisconnectTime()));
        DonAsynchron.withCallback(future,
                __ -> callback.onSuccess(),
                t -> {
                    log.warn("[{}] Failed to process device disconnect message for device [{}]", tenantId.getId(), deviceId.getId(), t);
                    callback.onFailure(t);
                });
    }

    void forwardToStateService(TransportProtos.DeviceInactivityProto deviceInactivityMsg, ScCallback callback) {
        if (statsEnabled) {
            stats.log(deviceInactivityMsg);
        }
        var tenantId = toTenantId(deviceInactivityMsg.getTenantIdMSB(), deviceInactivityMsg.getTenantIdLSB());
        var deviceId = new DeviceId(new UUID(deviceInactivityMsg.getDeviceIdMSB(), deviceInactivityMsg.getDeviceIdLSB()));
        ListenableFuture<?> future = deviceActivityEventsExecutor.submit(() -> stateService.onDeviceInactivity(tenantId, deviceId, deviceInactivityMsg.getLastInactivityTime()));
        DonAsynchron.withCallback(future,
                __ -> callback.onSuccess(),
                t -> {
                    log.warn("[{}] Failed to process device inactivity message for device [{}]", tenantId.getId(), deviceId.getId(), t);
                    callback.onFailure(t);
                });
    }

    void forwardToStateService(TransportProtos.DeviceInactivityTimeoutUpdateProto deviceInactivityTimeoutUpdateMsg, ScCallback callback) {
        if (statsEnabled) {
            stats.log(deviceInactivityTimeoutUpdateMsg);
        }
        var tenantId = toTenantId(deviceInactivityTimeoutUpdateMsg.getTenantIdMSB(), deviceInactivityTimeoutUpdateMsg.getTenantIdLSB());
        var deviceId = new DeviceId(new UUID(deviceInactivityTimeoutUpdateMsg.getDeviceIdMSB(), deviceInactivityTimeoutUpdateMsg.getDeviceIdLSB()));
        ListenableFuture<?> future = deviceActivityEventsExecutor.submit(() -> stateService.onDeviceInactivityTimeoutUpdate(tenantId, deviceId, deviceInactivityTimeoutUpdateMsg.getInactivityTimeout()));
        DonAsynchron.withCallback(future,
                __ -> callback.onSuccess(),
                t -> {
                    log.warn("[{}] Failed to process device inactivity timeout update message for device [{}]", tenantId.getId(), deviceId.getId(), t);
                    callback.onFailure(t);
                });
    }

    private void forwardToSchedulerService(SchedulerServiceMsgProto schedulerServiceMsg, ScCallback callback) {
        if (statsEnabled) {
            stats.log(schedulerServiceMsg);
        }
        schedulerService.onQueueMsg(schedulerServiceMsg, callback);
    }

    private void forwardToDownlinkService(IntegrationDownlinkMsgProto integrationDownlinkMsg, ScCallback callback) {
        downlinkService.onDownlinkToRemoteIntegrationMsg(integrationDownlinkMsg, callback);
    }

    private void forwardToIntegrationManagerService(IntegrationValidationResponseProto integrationDownlinkMsg, ScCallback callback) {
        integrationManagerService.handleValidationResponse(integrationDownlinkMsg, callback);
    }


    void forwardToRuleEngineCallService(RestApiCallResponseMsgProto restApiCallResponseMsg, ScCallback callback) {
        ruleEngineCallService.onQueueMsg(restApiCallResponseMsg, callback);
    }

    private void forwardToNotificationSchedulerService(TransportProtos.NotificationSchedulerServiceMsg msg, ScCallback callback) {
        TenantId tenantId = toTenantId(msg.getTenantIdMSB(), msg.getTenantIdLSB());
        NotificationRequestId notificationRequestId = new NotificationRequestId(new UUID(msg.getRequestIdMSB(), msg.getRequestIdLSB()));
        try {
            notificationSchedulerService.scheduleNotificationRequest(tenantId, notificationRequestId, msg.getTs());
            callback.onSuccess();
        } catch (Exception e) {
            callback.onFailure(new RuntimeException("Failed to schedule notification request", e));
        }
    }

    private void forwardToDeviceActor(TransportToDeviceActorMsg toDeviceActorMsg, ScCallback callback) {
        if (statsEnabled) {
            stats.log(toDeviceActorMsg);
        }
        actorContext.tell(new TransportToDeviceActorMsgWrapper(toDeviceActorMsg, callback));
    }

    private void forwardToEventService(ErrorEventProto eventProto, ScCallback callback) {
        Event event = ErrorEvent.builder()
                .tenantId(toTenantId(eventProto.getTenantIdMSB(), eventProto.getTenantIdLSB()))
                .entityId(new UUID(eventProto.getEntityIdMSB(), eventProto.getEntityIdLSB()))
                .serviceId(eventProto.getServiceId())
                .ts(System.currentTimeMillis())
                .method(eventProto.getMethod())
                .error(eventProto.getError())
                .build();
        forwardToEventService(event, callback);
    }

    private void forwardToEventService(LifecycleEventProto eventProto, ScCallback callback) {
        Event event = LifecycleEvent.builder()
                .tenantId(toTenantId(eventProto.getTenantIdMSB(), eventProto.getTenantIdLSB()))
                .entityId(new UUID(eventProto.getEntityIdMSB(), eventProto.getEntityIdLSB()))
                .serviceId(eventProto.getServiceId())
                .ts(System.currentTimeMillis())
                .lcEventType(eventProto.getLcEventType())
                .success(eventProto.getSuccess())
                .error(StringUtils.isNotEmpty(eventProto.getError()) ? eventProto.getError() : null)
                .build();
        forwardToEventService(event, callback);
    }

    private void forwardToEventService(Event event, ScCallback callback) {
        DonAsynchron.withCallback(actorContext.getEventService().saveAsync(event),
                result -> callback.onSuccess(),
                callback::onFailure,
                actorContext.getDbCallbackExecutor());
    }

    private void throwNotHandled(Object msg, ScCallback callback) {
        log.warn("Message not handled: {}", msg);
        callback.onFailure(new RuntimeException("Message not handled!"));
    }

    private TenantId toTenantId(long tenantIdMSB, long tenantIdLSB) {
        return TenantId.fromUUID(new UUID(tenantIdMSB, tenantIdLSB));
    }

    @Override
    protected void stopConsumers() {
        super.stopConsumers();
        mainConsumer.stop();
        mainConsumer.awaitStop();
        usageStatsConsumer.stop();
        firmwareStatesConsumer.stop();
        integrationApiConsumer.stop();
    }

}
