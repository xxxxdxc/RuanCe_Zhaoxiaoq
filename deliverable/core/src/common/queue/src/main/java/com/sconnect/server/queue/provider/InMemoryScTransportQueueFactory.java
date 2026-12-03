// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.provider;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.gen.transport.TransportProtos.TransportApiRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.TransportApiResponseMsg;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.ScQueueRequestTemplate;
import com.sconnect.server.queue.common.DefaultScQueueRequestTemplate;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.memory.InMemoryStorage;
import com.sconnect.server.queue.memory.InMemoryScQueueConsumer;
import com.sconnect.server.queue.memory.InMemoryScQueueProducer;
import com.sconnect.server.queue.settings.ScQueueCoreSettings;
import com.sconnect.server.queue.settings.ScQueueTransportApiSettings;
import com.sconnect.server.queue.settings.ScQueueTransportNotificationSettings;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Component
@ConditionalOnExpression("'${queue.type:null}'=='in-memory' && (('${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' && '${transport.api_enabled:true}'=='true') || '${service.type:null}'=='" + ScServiceTypes.TRANSPORT + "')")
@Slf4j
public class InMemoryScTransportQueueFactory implements ScTransportQueueFactory {
    private final ScQueueTransportApiSettings transportApiSettings;
    private final ScQueueTransportNotificationSettings transportNotificationSettings;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScQueueCoreSettings coreSettings;
    private final InMemoryStorage storage;
    private final TopicService topicService;

    public InMemoryScTransportQueueFactory(ScQueueTransportApiSettings transportApiSettings,
                                           ScQueueTransportNotificationSettings transportNotificationSettings,
                                           ScServiceInfoProvider serviceInfoProvider,
                                           ScQueueCoreSettings coreSettings,
                                           InMemoryStorage storage,
                                           TopicService topicService) {
        this.transportApiSettings = transportApiSettings;
        this.transportNotificationSettings = transportNotificationSettings;
        this.serviceInfoProvider = serviceInfoProvider;
        this.coreSettings = coreSettings;
        this.storage = storage;
        this.topicService = topicService;
    }

    @Override
    public ScQueueRequestTemplate<ScProtoQueueMsg<TransportApiRequestMsg>, ScProtoQueueMsg<TransportApiResponseMsg>> createTransportApiRequestTemplate() {
        InMemoryScQueueProducer<ScProtoQueueMsg<TransportApiRequestMsg>> producerTemplate =
                new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(transportApiSettings.getRequestsTopic()));

        InMemoryScQueueConsumer<ScProtoQueueMsg<TransportApiResponseMsg>> consumerTemplate =
                new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(transportApiSettings.getResponsesTopic() + "." + serviceInfoProvider.getServiceId()));

        DefaultScQueueRequestTemplate.DefaultScQueueRequestTemplateBuilder
                <ScProtoQueueMsg<TransportApiRequestMsg>, ScProtoQueueMsg<TransportApiResponseMsg>> templateBuilder = DefaultScQueueRequestTemplate.builder();

        templateBuilder.queueAdmin(new ScQueueAdmin() {
            @Override
            public void createTopicIfNotExists(String topic, String properties, boolean force) {}

            @Override
            public void destroy() {}

            @Override
            public void deleteTopic(String topic) {}
        });

        templateBuilder.requestTemplate(producerTemplate);
        templateBuilder.responseTemplate(consumerTemplate);
        templateBuilder.maxPendingRequests(transportApiSettings.getMaxPendingRequests());
        templateBuilder.maxRequestTimeout(transportApiSettings.getMaxRequestsTimeout());
        templateBuilder.pollInterval(transportApiSettings.getResponsePollInterval());
        return templateBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createRuleEngineMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(transportApiSettings.getRequestsTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> createScCoreMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(coreSettings.getTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> createScCoreNotificationsMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(coreSettings.getTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToTransportMsg>> createTransportNotificationsConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(transportNotificationSettings.getNotificationsTopic() + "." + serviceInfoProvider.getServiceId()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToUsageStatsServiceMsg>> createToUsageStatsServiceMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(coreSettings.getUsageStatsTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToHousekeeperServiceMsg>> createHousekeeperMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(coreSettings.getHousekeeperTopic()));
    }

}
