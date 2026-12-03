// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.provider;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToHousekeeperServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToUsageStatsServiceMsg;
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
import com.sconnect.server.queue.kafka.ScKafkaAdmin;
import com.sconnect.server.queue.kafka.ScKafkaConsumerStatsService;
import com.sconnect.server.queue.kafka.ScKafkaConsumerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaProducerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaSettings;
import com.sconnect.server.queue.kafka.ScKafkaTopicConfigs;
import com.sconnect.server.queue.settings.ScQueueCoreSettings;
import com.sconnect.server.queue.settings.ScQueueRuleEngineSettings;
import com.sconnect.server.queue.settings.ScQueueTransportApiSettings;
import com.sconnect.server.queue.settings.ScQueueTransportNotificationSettings;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Component
@ConditionalOnExpression("'${queue.type:null}'=='kafka' && (('${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' && '${transport.api_enabled:true}'=='true') || '${service.type:null}'=='" + ScServiceTypes.TRANSPORT + "')")
@Slf4j
public class KafkaScTransportQueueFactory implements ScTransportQueueFactory {

    private final ScKafkaSettings kafkaSettings;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScQueueCoreSettings coreSettings;
    private final ScQueueRuleEngineSettings ruleEngineSettings;
    private final ScQueueTransportApiSettings transportApiSettings;
    private final ScQueueTransportNotificationSettings transportNotificationSettings;
    private final ScKafkaConsumerStatsService consumerStatsService;
    private final TopicService topicService;

    private final ScQueueAdmin coreAdmin;
    private final ScQueueAdmin ruleEngineAdmin;
    private final ScQueueAdmin transportApiRequestAdmin;
    private final ScQueueAdmin transportApiResponseAdmin;
    private final ScQueueAdmin notificationAdmin;
    private final ScQueueAdmin housekeeperAdmin;

    public KafkaScTransportQueueFactory(ScKafkaSettings kafkaSettings,
                                        ScServiceInfoProvider serviceInfoProvider,
                                        ScQueueCoreSettings coreSettings,
                                        ScQueueRuleEngineSettings ruleEngineSettings,
                                        ScQueueTransportApiSettings transportApiSettings,
                                        ScQueueTransportNotificationSettings transportNotificationSettings,
                                        ScKafkaConsumerStatsService consumerStatsService,
                                        ScKafkaTopicConfigs kafkaTopicConfigs,
                                        TopicService topicService) {
        this.kafkaSettings = kafkaSettings;
        this.serviceInfoProvider = serviceInfoProvider;
        this.coreSettings = coreSettings;
        this.ruleEngineSettings = ruleEngineSettings;
        this.transportApiSettings = transportApiSettings;
        this.transportNotificationSettings = transportNotificationSettings;
        this.consumerStatsService = consumerStatsService;
        this.topicService = topicService;

        this.coreAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getCoreConfigs());
        this.ruleEngineAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getRuleEngineConfigs());
        this.transportApiRequestAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getTransportApiRequestConfigs());
        this.transportApiResponseAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getTransportApiResponseConfigs());
        this.notificationAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getNotificationsConfigs());
        this.housekeeperAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getHousekeeperConfigs());
    }

    @Override
    public ScQueueRequestTemplate<ScProtoQueueMsg<TransportApiRequestMsg>, ScProtoQueueMsg<TransportApiResponseMsg>> createTransportApiRequestTemplate() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<TransportApiRequestMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("transport-api-request-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(transportApiSettings.getRequestsTopic()));
        requestBuilder.admin(transportApiRequestAdmin);

        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<TransportApiResponseMsg>> responseBuilder = ScKafkaConsumerTemplate.builder();
        responseBuilder.settings(kafkaSettings);
        responseBuilder.topic(topicService.buildTopicName(transportApiSettings.getResponsesTopic() + "." + serviceInfoProvider.getServiceId()));
        responseBuilder.clientId("transport-api-response-" + serviceInfoProvider.getServiceId());
        responseBuilder.groupId(topicService.buildTopicName("transport-node-" + serviceInfoProvider.getServiceId()));
        responseBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), TransportApiResponseMsg.parseFrom(msg.getData()), msg.getHeaders()));
        responseBuilder.admin(transportApiResponseAdmin);
        responseBuilder.statsService(consumerStatsService);

        DefaultScQueueRequestTemplate.DefaultScQueueRequestTemplateBuilder
                <ScProtoQueueMsg<TransportApiRequestMsg>, ScProtoQueueMsg<TransportApiResponseMsg>> templateBuilder = DefaultScQueueRequestTemplate.builder();
        templateBuilder.queueAdmin(transportApiResponseAdmin);
        templateBuilder.requestTemplate(requestBuilder.build());
        templateBuilder.responseTemplate(responseBuilder.build());
        templateBuilder.maxPendingRequests(transportApiSettings.getMaxPendingRequests());
        templateBuilder.maxRequestTimeout(transportApiSettings.getMaxRequestsTimeout());
        templateBuilder.pollInterval(transportApiSettings.getResponsePollInterval());
        return templateBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createRuleEngineMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToRuleEngineMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("transport-node-rule-engine-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(ruleEngineSettings.getTopic()));
        requestBuilder.admin(ruleEngineAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> createScCoreMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCoreMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("transport-node-core-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getTopic()));
        requestBuilder.admin(coreAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> createScCoreNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCoreNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("transport-node-to-core-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToTransportMsg>> createTransportNotificationsConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToTransportMsg>> responseBuilder = ScKafkaConsumerTemplate.builder();
        responseBuilder.settings(kafkaSettings);
        responseBuilder.topic(topicService.buildTopicName(transportNotificationSettings.getNotificationsTopic() + "." + serviceInfoProvider.getServiceId()));
        responseBuilder.clientId("transport-api-notifications-" + serviceInfoProvider.getServiceId());
        responseBuilder.groupId(topicService.buildTopicName("transport-node-" + serviceInfoProvider.getServiceId()));
        responseBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToTransportMsg.parseFrom(msg.getData()), msg.getHeaders()));
        responseBuilder.admin(notificationAdmin);
        responseBuilder.statsService(consumerStatsService);
        return responseBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> createToUsageStatsServiceMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToUsageStatsServiceMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("transport-node-us-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getUsageStatsTopic()));
        requestBuilder.admin(coreAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperMsgProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<ToHousekeeperServiceMsg>>builder()
                .settings(kafkaSettings)
                .clientId("sc-transport-housekeeper-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(coreSettings.getHousekeeperTopic()))
                .admin(housekeeperAdmin)
                .build();
    }

    @PreDestroy
    private void destroy() {
        if (coreAdmin != null) {
            coreAdmin.destroy();
        }
        if (ruleEngineAdmin != null) {
            ruleEngineAdmin.destroy();
        }
        if (transportApiRequestAdmin != null) {
            transportApiRequestAdmin.destroy();
        }
        if (transportApiResponseAdmin != null) {
            transportApiResponseAdmin.destroy();
        }
        if (notificationAdmin != null) {
            notificationAdmin.destroy();
        }
    }
}
