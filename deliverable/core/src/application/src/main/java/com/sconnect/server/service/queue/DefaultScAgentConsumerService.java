// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.queue;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.dao.resource.ScResourceDataCache;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.gen.transport.TransportProtos.AgentAppEventNotificationProto;
import com.sconnect.server.gen.transport.TransportProtos.ToAgentNotificationMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;
import com.sconnect.server.queue.provider.ScCoreQueueFactory;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.agent.AgentContextComponent;
import com.sconnect.server.service.agent.AgentRpcService;
import com.sconnect.server.service.apiusage.ScApiUsageStateService;
import com.sconnect.server.service.profile.ScAssetProfileCache;
import com.sconnect.server.service.profile.ScDeviceProfileCache;
import com.sconnect.server.service.queue.processing.AbstractConsumerService;
import com.sconnect.server.service.security.auth.jwt.settings.JwtSettingsService;

import java.util.UUID;

@Service
@ScCoreComponent
public class DefaultScAgentConsumerService extends AbstractConsumerService<ToAgentNotificationMsg> {

    private static final String CONSUMER_NAME = "sc-agent";

    @Value("${queue.agent.poll-interval:25}")
    private int pollInterval;
    @Value("${queue.agent.pack-processing-timeout:10000}")
    private int packProcessingTimeout;

    private final ScCoreQueueFactory queueFactory;
    private final AgentContextComponent ctx;

    public DefaultScAgentConsumerService(ScCoreQueueFactory queueFactory,
                                         ActorSystemContext actorContext,
                                         AgentContextComponent ctx,
                                         ScTenantProfileCache tenantProfileCache,
                                         ScDeviceProfileCache deviceProfileCache,
                                         ScAssetProfileCache assetProfileCache,
                                         ScResourceDataCache scResourceDataCache,
                                         ScApiUsageStateService apiUsageStateService,
                                         PartitionService partitionService,
                                         ApplicationEventPublisher eventPublisher,
                                         JwtSettingsService jwtSettingsService
                                         ) {
        super(actorContext, tenantProfileCache, deviceProfileCache, assetProfileCache, scResourceDataCache, apiUsageStateService, partitionService,
                eventPublisher, jwtSettingsService);
        this.queueFactory = queueFactory;
        this.ctx = ctx;
    }

    @PostConstruct
    public void init() {
        super.init(CONSUMER_NAME);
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
    protected ScQueueConsumer<ScProtoQueueMsg<ToAgentNotificationMsg>> createNotificationsConsumer() {
        return queueFactory.createToAgentNotificationsMsgConsumer();
    }

    @Override
    protected void handleNotification(UUID id, ScProtoQueueMsg<ToAgentNotificationMsg> msg, ScCallback callback) {
        try {
            ToAgentNotificationMsg notification = msg.getValue();
            if (notification.hasAgentAppEventNotification()) {
                processAgentEventApp(notification);
            } else if (notification.hasLogStreamRequest()) {
                AgentRpcService agentRpcService = ctx.getAgentRpcService();
                if (agentRpcService != null) {
                    agentRpcService.processLogStreamRequest(notification.getLogStreamRequest());
                } else {
                    log.debug("No AgentRpcService available (agent functionality disabled), ignoring msg: {}", notification);
                }
            }
            callback.onSuccess();
        } catch (Exception e) {
            log.warn("Failed to process agent notification message", e);
            callback.onFailure(e);
        }
    }

    private void processAgentEventApp(ToAgentNotificationMsg notification) {
        AgentAppEventNotificationProto agentAppEventNotification = notification.getAgentAppEventNotification();
        ctx.getAgentEventProcessor().onEventNotification(agentAppEventNotification);
    }

    @Override
    protected void onScApplicationEvent(PartitionChangeEvent event) {}
}
