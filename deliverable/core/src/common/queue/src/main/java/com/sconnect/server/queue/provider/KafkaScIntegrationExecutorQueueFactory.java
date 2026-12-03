// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.queue.provider;

import com.google.protobuf.util.JsonFormat;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.gen.integration.IntegrationApiRequestMsg;
import com.sconnect.server.gen.integration.IntegrationApiResponseMsg;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.js.JsInvokeProtos;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.ToHousekeeperServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToUsageStatsServiceMsg;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.ScQueueRequestTemplate;
import com.sconnect.server.queue.common.DefaultScQueueRequestTemplate;
import com.sconnect.server.queue.common.ScProtoJsQueueMsg;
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
import com.sconnect.server.queue.settings.ScQueueIntegrationApiSettings;
import com.sconnect.server.queue.settings.ScQueueIntegrationExecutorSettings;
import com.sconnect.server.queue.settings.ScQueueRemoteJsInvokeSettings;
import com.sconnect.server.queue.settings.ScQueueRuleEngineSettings;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Component
@ConditionalOnExpression("'${queue.type:null}'=='kafka' && '${service.type:null}'=='" + ScServiceTypes.INTEGRATION_EXECUTOR + "'")
public class KafkaScIntegrationExecutorQueueFactory implements ScIntegrationExecutorQueueFactory {

    private final TopicService topicService;
    private final ScKafkaSettings kafkaSettings;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScQueueCoreSettings coreSettings;
    private final ScQueueRuleEngineSettings ruleEngineSettings;
    private final ScQueueIntegrationApiSettings integrationApiSettings;
    private final ScQueueRemoteJsInvokeSettings jsInvokeSettings;
    private final ScKafkaConsumerStatsService consumerStatsService;
    private final ScQueueIntegrationExecutorSettings integrationExecutorSettings;

    private final ScQueueAdmin coreAdmin;
    private final ScQueueAdmin ruleEngineAdmin;
    private final ScQueueAdmin jsExecutorRequestAdmin;
    private final ScQueueAdmin jsExecutorResponseAdmin;
    private final ScQueueAdmin integrationApiRequestAdmin;
    private final ScQueueAdmin integrationApiResponseAdmin;
    private final ScQueueAdmin notificationAdmin;
    private final ScQueueAdmin housekeeperAdmin;

    private final AtomicLong integrationConsumerCount = new AtomicLong();

    public KafkaScIntegrationExecutorQueueFactory(TopicService topicService,
                                                  ScKafkaSettings kafkaSettings,
                                                  ScServiceInfoProvider serviceInfoProvider,
                                                  ScQueueCoreSettings coreSettings,
                                                  ScQueueRuleEngineSettings ruleEngineSettings,
                                                  ScQueueIntegrationApiSettings integrationApiSettings,
                                                  ScQueueRemoteJsInvokeSettings jsInvokeSettings,
                                                  ScKafkaConsumerStatsService consumerStatsService,
                                                  ScQueueIntegrationExecutorSettings integrationExecutorSettings,
                                                  ScKafkaTopicConfigs kafkaTopicConfigs) {
        this.topicService = topicService;
        this.kafkaSettings = kafkaSettings;
        this.serviceInfoProvider = serviceInfoProvider;
        this.coreSettings = coreSettings;
        this.ruleEngineSettings = ruleEngineSettings;
        this.integrationApiSettings = integrationApiSettings;
        this.jsInvokeSettings = jsInvokeSettings;
        this.consumerStatsService = consumerStatsService;
        this.integrationExecutorSettings = integrationExecutorSettings;

        this.coreAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getCoreConfigs());
        this.ruleEngineAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getRuleEngineConfigs());
        this.jsExecutorRequestAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getJsExecutorRequestConfigs());
        this.jsExecutorResponseAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getJsExecutorResponseConfigs());
        this.integrationApiRequestAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getIntegrationApiRequestConfigs());
        this.integrationApiResponseAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getIntegrationApiResponseConfigs());
        this.notificationAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getNotificationsConfigs());
        this.housekeeperAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getHousekeeperConfigs());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreIntegrationMsg>> createScCoreIntegrationMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCoreIntegrationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-ie-to-core-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(integrationExecutorSettings.getUplinkTopic()));
        requestBuilder.admin(coreAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCoreNotificationMsg>> createScCoreNotificationMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<TransportProtos.ToCoreNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-ie-to-core-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createRuleEngineMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<TransportProtos.ToRuleEngineMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-ie-to-rule-engine-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(ruleEngineSettings.getTopic()));
        requestBuilder.admin(ruleEngineAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> createToIntegrationExecutorNotificationsMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.getNotificationsTopic(ServiceType.SC_INTEGRATION_EXECUTOR, serviceInfoProvider.getServiceId()).getFullTopicName());
        consumerBuilder.clientId("sc-ie-notifications-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("ie-notifications-node-" + serviceInfoProvider.getServiceId()));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToIntegrationExecutorNotificationMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(notificationAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> createToIntegrationExecutorDownlinkMsgConsumer(IntegrationType integrationType) {
        String queueName = integrationType.name();
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(integrationExecutorSettings.getIntegrationDownlinkTopic(integrationType)));
        consumerBuilder.clientId("ie-" + queueName + "-consumer-" + serviceInfoProvider.getServiceId() + "-" + integrationConsumerCount.incrementAndGet());
        consumerBuilder.groupId(topicService.buildTopicName("ie-" + queueName + "-consumer"));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToIntegrationExecutorDownlinkMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(ruleEngineAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    @Bean
    public ScQueueRequestTemplate<ScProtoJsQueueMsg<JsInvokeProtos.RemoteJsRequest>, ScProtoQueueMsg<JsInvokeProtos.RemoteJsResponse>> createRemoteJsRequestTemplate() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoJsQueueMsg<JsInvokeProtos.RemoteJsRequest>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("producer-js-invoke-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(jsInvokeSettings.getRequestTopic());
        requestBuilder.admin(jsExecutorRequestAdmin);

        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<JsInvokeProtos.RemoteJsResponse>> responseBuilder = ScKafkaConsumerTemplate.builder();
        responseBuilder.settings(kafkaSettings);
        responseBuilder.topic(jsInvokeSettings.getResponseTopic() + "." + serviceInfoProvider.getServiceId());
        responseBuilder.clientId("js-" + serviceInfoProvider.getServiceId());
        responseBuilder.groupId(topicService.buildTopicName("ie-node-") + serviceInfoProvider.getServiceId());
        responseBuilder.decoder(msg -> {
                    JsInvokeProtos.RemoteJsResponse.Builder builder = JsInvokeProtos.RemoteJsResponse.newBuilder();
                    JsonFormat.parser().ignoringUnknownFields().merge(new String(msg.getData(), StandardCharsets.UTF_8), builder);
                    return new ScProtoQueueMsg<>(msg.getKey(), builder.build(), msg.getHeaders());
                }
        );
        responseBuilder.admin(jsExecutorResponseAdmin);
        responseBuilder.statsService(consumerStatsService);

        DefaultScQueueRequestTemplate.DefaultScQueueRequestTemplateBuilder
                <ScProtoJsQueueMsg<JsInvokeProtos.RemoteJsRequest>, ScProtoQueueMsg<JsInvokeProtos.RemoteJsResponse>> builder = DefaultScQueueRequestTemplate.builder();
        builder.queueAdmin(jsExecutorResponseAdmin);
        builder.requestTemplate(requestBuilder.build());
        builder.responseTemplate(responseBuilder.build());
        builder.maxPendingRequests(jsInvokeSettings.getMaxPendingRequests());
        builder.maxRequestTimeout(jsInvokeSettings.getMaxRequestsTimeout());
        builder.pollInterval(jsInvokeSettings.getResponsePollInterval());
        return builder.build();
    }

    @Override
    @Bean
    public ScQueueRequestTemplate<ScProtoQueueMsg<IntegrationApiRequestMsg>, ScProtoQueueMsg<IntegrationApiResponseMsg>> createIntegrationApiRequestTemplate() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<IntegrationApiRequestMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("integration-api-request-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(integrationApiSettings.getRequestsTopic()));
        requestBuilder.admin(integrationApiRequestAdmin);

        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<IntegrationApiResponseMsg>> responseBuilder = ScKafkaConsumerTemplate.builder();
        responseBuilder.settings(kafkaSettings);
        responseBuilder.topic(topicService.buildTopicName(integrationApiSettings.getResponsesTopic() + "." + serviceInfoProvider.getServiceId()));
        responseBuilder.clientId("integration-api-response-" + serviceInfoProvider.getServiceId());
        responseBuilder.groupId(topicService.buildTopicName("integration-node-" + serviceInfoProvider.getServiceId()));
        responseBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), IntegrationApiResponseMsg.parseFrom(msg.getData()), msg.getHeaders()));
        responseBuilder.admin(integrationApiResponseAdmin);
        responseBuilder.statsService(consumerStatsService);

        DefaultScQueueRequestTemplate.DefaultScQueueRequestTemplateBuilder
                <ScProtoQueueMsg<IntegrationApiRequestMsg>, ScProtoQueueMsg<IntegrationApiResponseMsg>> templateBuilder = DefaultScQueueRequestTemplate.builder();
        templateBuilder.queueAdmin(integrationApiResponseAdmin);
        templateBuilder.requestTemplate(requestBuilder.build());
        templateBuilder.responseTemplate(responseBuilder.build());
        templateBuilder.maxPendingRequests(integrationApiSettings.getMaxPendingRequests());
        templateBuilder.maxRequestTimeout(integrationApiSettings.getMaxRequestsTimeout());
        templateBuilder.pollInterval(integrationApiSettings.getResponsePollInterval());
        return templateBuilder.build();
    }

    @PreDestroy
    private void destroy() {
        if (coreAdmin != null) {
            coreAdmin.destroy();
        }
        if (ruleEngineAdmin != null) {
            ruleEngineAdmin.destroy();
        }
        if (jsExecutorRequestAdmin != null) {
            jsExecutorRequestAdmin.destroy();
        }
        if (jsExecutorResponseAdmin != null) {
            jsExecutorResponseAdmin.destroy();
        }
        if (integrationApiRequestAdmin != null) {
            integrationApiRequestAdmin.destroy();
        }
        if (integrationApiResponseAdmin != null) {
            integrationApiResponseAdmin.destroy();
        }
        if (notificationAdmin != null) {
            notificationAdmin.destroy();
        }
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> createToUsageStatsServiceMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToUsageStatsServiceMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-ie-us-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(coreSettings.getUsageStatsTopic());
        requestBuilder.admin(coreAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperMsgProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<ToHousekeeperServiceMsg>>builder()
                .settings(kafkaSettings)
                .clientId("sc-ie-housekeeper-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(coreSettings.getHousekeeperTopic()))
                .admin(housekeeperAdmin)
                .build();
    }

}
