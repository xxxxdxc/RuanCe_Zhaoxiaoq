// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.provider;

import com.google.protobuf.util.JsonFormat;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.gen.integration.IntegrationApiRequestMsg;
import com.sconnect.server.gen.integration.IntegrationApiResponseMsg;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.js.JsInvokeProtos;
import com.sconnect.server.gen.transport.TransportProtos.AgentBulkOperationMsg;
import com.sconnect.server.gen.transport.TransportProtos.FromEdgeQueryMsg;
import com.sconnect.server.gen.transport.TransportProtos.JobStatsMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToAgentNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeEventNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToHousekeeperServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToOtaPackageStateServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToScReportNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToUsageStatsServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToVersionControlServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.TransportApiRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.TransportApiResponseMsg;
import com.sconnect.server.queue.ScEdgeQueueAdmin;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.ScQueueRequestTemplate;
import com.sconnect.server.queue.common.DefaultScQueueRequestTemplate;
import com.sconnect.server.queue.common.ScProtoJsQueueMsg;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.edgequery.EdgeQueryConfig;
import com.sconnect.server.queue.kafka.ScKafkaAdmin;
import com.sconnect.server.queue.kafka.ScKafkaConsumerStatsService;
import com.sconnect.server.queue.kafka.ScKafkaConsumerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaProducerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaSettings;
import com.sconnect.server.queue.kafka.ScKafkaTopicConfigs;
import com.sconnect.server.queue.settings.TasksQueueConfig;
import com.sconnect.server.queue.settings.ScQueueCalculatedFieldSettings;
import com.sconnect.server.queue.settings.ScQueueCoreSettings;
import com.sconnect.server.queue.settings.ScQueueEdgeSettings;
import com.sconnect.server.queue.settings.ScQueueIntegrationApiSettings;
import com.sconnect.server.queue.settings.ScQueueIntegrationExecutorSettings;
import com.sconnect.server.queue.settings.ScQueueRemoteJsInvokeSettings;
import com.sconnect.server.queue.settings.ScQueueRuleEngineSettings;
import com.sconnect.server.queue.settings.ScQueueTransportApiSettings;
import com.sconnect.server.queue.settings.ScQueueTransportNotificationSettings;
import com.sconnect.server.queue.settings.ScQueueVersionControlSettings;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Component
@ConditionalOnExpression("'${queue.type:null}'=='kafka' && '${service.type:null}'=='" + ScServiceTypes.CORE + "'")
public class KafkaScCoreQueueFactory implements ScCoreQueueFactory {

    private final TopicService topicService;
    private final ScKafkaSettings kafkaSettings;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScQueueCoreSettings coreSettings;
    private final ScQueueRuleEngineSettings ruleEngineSettings;
    private final ScQueueTransportApiSettings transportApiSettings;
    private final ScQueueIntegrationApiSettings integrationApiSettings;
    private final ScQueueRemoteJsInvokeSettings jsInvokeSettings;
    private final ScQueueVersionControlSettings vcSettings;
    private final ScKafkaConsumerStatsService consumerStatsService;
    private final ScQueueTransportNotificationSettings transportNotificationSettings;
    private final ScQueueEdgeSettings edgeSettings;
    private final ScQueueIntegrationExecutorSettings integrationExecutorSettings;
    private final ScQueueCalculatedFieldSettings calculatedFieldSettings;
    private final EdgeQueryConfig edgeQueryConfig;
    private final TasksQueueConfig tasksQueueConfig;

    private final ScQueueAdmin coreAdmin;
    private final ScQueueAdmin ruleEngineAdmin;
    private final ScQueueAdmin jsExecutorRequestAdmin;
    private final ScQueueAdmin jsExecutorResponseAdmin;
    private final ScQueueAdmin transportApiRequestAdmin;
    private final ScQueueAdmin transportApiResponseAdmin;
    private final ScQueueAdmin integrationApiRequestAdmin;
    private final ScQueueAdmin integrationApiResponseAdmin;
    private final ScQueueAdmin notificationAdmin;
    private final ScQueueAdmin fwUpdatesAdmin;
    private final ScQueueAdmin vcAdmin;
    private final ScQueueAdmin housekeeperAdmin;
    private final ScQueueAdmin housekeeperReprocessingAdmin;
    private final ScEdgeQueueAdmin edgeAdmin;
    private final ScQueueAdmin edgeEventAdmin;
    private final ScQueueAdmin cfAdmin;
    private final ScQueueAdmin edgeQueryEventsAdmin;
    private final ScKafkaAdmin edgeQueryRequestsAdmin;
    private final ScQueueAdmin tasksAdmin;
    private final ScQueueAdmin agentBulkOpsAdmin;

    private final AtomicLong integrationConsumerCount = new AtomicLong();
    private final AtomicLong coreConsumerCount = new AtomicLong();
    private final AtomicLong edgeConsumerCount = new AtomicLong();

    public KafkaScCoreQueueFactory(TopicService topicService,
                                   ScKafkaSettings kafkaSettings,
                                   ScServiceInfoProvider serviceInfoProvider,
                                   ScQueueCoreSettings coreSettings,
                                   ScQueueRuleEngineSettings ruleEngineSettings,
                                   ScQueueTransportApiSettings transportApiSettings,
                                   ScQueueIntegrationApiSettings integrationApiSettings,
                                   ScQueueRemoteJsInvokeSettings jsInvokeSettings,
                                   ScQueueVersionControlSettings vcSettings,
                                   ScQueueEdgeSettings edgeSettings,
                                   ScKafkaConsumerStatsService consumerStatsService,
                                   ScQueueTransportNotificationSettings transportNotificationSettings,
                                   ScQueueIntegrationExecutorSettings integrationExecutorSettings,
                                   ScQueueCalculatedFieldSettings calculatedFieldSettings,
                                   EdgeQueryConfig edgeQueryConfig,
                                   TasksQueueConfig tasksQueueConfig,
                                   ScKafkaTopicConfigs kafkaTopicConfigs) {
        this.topicService = topicService;
        this.kafkaSettings = kafkaSettings;
        this.serviceInfoProvider = serviceInfoProvider;
        this.coreSettings = coreSettings;
        this.ruleEngineSettings = ruleEngineSettings;
        this.transportApiSettings = transportApiSettings;
        this.integrationApiSettings = integrationApiSettings;
        this.jsInvokeSettings = jsInvokeSettings;
        this.vcSettings = vcSettings;
        this.consumerStatsService = consumerStatsService;
        this.transportNotificationSettings = transportNotificationSettings;
        this.edgeSettings = edgeSettings;
        this.integrationExecutorSettings = integrationExecutorSettings;
        this.calculatedFieldSettings = calculatedFieldSettings;
        this.edgeQueryConfig = edgeQueryConfig;
        this.tasksQueueConfig = tasksQueueConfig;

        this.coreAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getCoreConfigs());
        this.ruleEngineAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getRuleEngineConfigs());
        this.jsExecutorRequestAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getJsExecutorRequestConfigs());
        this.jsExecutorResponseAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getJsExecutorResponseConfigs());
        this.transportApiRequestAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getTransportApiRequestConfigs());
        this.transportApiResponseAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getTransportApiResponseConfigs());
        this.integrationApiRequestAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getIntegrationApiRequestConfigs());
        this.integrationApiResponseAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getIntegrationApiResponseConfigs());
        this.notificationAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getNotificationsConfigs());
        this.fwUpdatesAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getFwUpdatesConfigs());
        this.vcAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getVcConfigs());
        this.housekeeperAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getHousekeeperConfigs());
        this.housekeeperReprocessingAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getHousekeeperReprocessingConfigs());
        this.edgeAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getEdgeConfigs());
        this.edgeEventAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getEdgeEventConfigs());
        this.cfAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getCalculatedFieldConfigs());
        this.edgeQueryEventsAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getEdgeQueryEventsConfigs());
        this.edgeQueryRequestsAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getEdgeQueryRequestsConfigs());
        this.tasksAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getTasksConfigs());
        this.agentBulkOpsAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getAgentBulkOpsConfigs());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToTransportMsg>> createTransportNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToTransportMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-transport-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(transportNotificationSettings.getNotificationsTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createRuleEngineMsgProducer() {
        return createRuleEngineProducerTemplate("sc-core-rule-engine-");
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> createRuleEngineNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-rule-engine-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(ruleEngineSettings.getTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> createScCoreMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCoreMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-to-core-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getTopic()));
        requestBuilder.admin(coreAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> createScCoreNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCoreNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-to-core-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.getNotificationsTopic(ServiceType.SC_CORE, serviceInfoProvider.getServiceId()).getFullTopicName());
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> createIntegrationExecutorNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-to-ie-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(integrationExecutorSettings.getNotificationsTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> createIntegrationExecutorDownlinkMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-to-ie-downlinks-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(integrationExecutorSettings.getDownlinkTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToCoreMsg>> createToCoreMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToCoreMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(coreSettings.getTopic()));
        consumerBuilder.clientId("sc-core-consumer-" + serviceInfoProvider.getServiceId() + "-" + coreConsumerCount.incrementAndGet());
        consumerBuilder.groupId(topicService.buildTopicName("sc-core-node"));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToCoreMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(coreAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToCoreNotificationMsg>> createToCoreNotificationsMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToCoreNotificationMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.getNotificationsTopic(ServiceType.SC_CORE, serviceInfoProvider.getServiceId()).getFullTopicName());
        consumerBuilder.clientId("sc-core-notifications-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-core-notifications-node-" + serviceInfoProvider.getServiceId()));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToCoreNotificationMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(notificationAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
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
    public ScQueueConsumer<ScProtoQueueMsg<ToCoreIntegrationMsg>> createToCoreIntegrationMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToCoreIntegrationMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(integrationExecutorSettings.getUplinkTopic()));
        consumerBuilder.clientId("sc-core-integrations-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-core-integrations-node"));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToCoreIntegrationMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(coreAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportApiRequestMsg>> createTransportApiRequestConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<TransportApiRequestMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(transportApiSettings.getRequestsTopic()));
        consumerBuilder.clientId("sc-core-transport-api-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-core-transport-api-consumer"));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), TransportApiRequestMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(transportApiRequestAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportApiResponseMsg>> createTransportApiResponseProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<TransportApiResponseMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-transport-api-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(transportApiSettings.getResponsesTopic()));
        requestBuilder.admin(transportApiResponseAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<IntegrationApiRequestMsg>> createIntegrationApiRequestConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<IntegrationApiRequestMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(integrationApiSettings.getRequestsTopic()));
        consumerBuilder.clientId("sc-core-integration-api-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-core-integration-api-consumer"));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), IntegrationApiRequestMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(integrationApiRequestAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<IntegrationApiResponseMsg>> createIntegrationApiResponseProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<IntegrationApiResponseMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-integration-api-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(integrationApiSettings.getResponsesTopic()));
        requestBuilder.admin(integrationApiResponseAdmin);
        return requestBuilder.build();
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
        responseBuilder.groupId(topicService.buildTopicName("rule-engine-node-") + serviceInfoProvider.getServiceId());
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
    public ScQueueConsumer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> createToUsageStatsServiceMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToUsageStatsServiceMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(coreSettings.getUsageStatsTopic()));
        consumerBuilder.clientId("sc-core-us-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-core-us-consumer"));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToUsageStatsServiceMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(coreAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> createToOtaPackageStateServiceMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(coreSettings.getOtaPackageTopic()));
        consumerBuilder.clientId("sc-core-ota-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-core-ota-consumer"));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToOtaPackageStateServiceMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(fwUpdatesAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> createToOtaPackageStateServiceMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-ota-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getOtaPackageTopic()));
        requestBuilder.admin(fwUpdatesAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> createToUsageStatsServiceMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToUsageStatsServiceMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-us-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getUsageStatsTopic()));
        requestBuilder.admin(coreAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createIntegrationRuleEngineMsgProducer() {
        return createRuleEngineProducerTemplate("sc-core-integration-rule-engine-");
    }

    private ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createRuleEngineProducerTemplate(String clientIdPrefix) {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToRuleEngineMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId(clientIdPrefix + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(ruleEngineSettings.getTopic()));
        requestBuilder.admin(ruleEngineAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToVersionControlServiceMsg>> createVersionControlMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToVersionControlServiceMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-versioncontrol-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(vcSettings.getTopic()));
        requestBuilder.admin(vcAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperMsgProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<ToHousekeeperServiceMsg>>builder()
                .settings(kafkaSettings)
                .clientId("sc-core-housekeeper-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(coreSettings.getHousekeeperTopic()))
                .admin(housekeeperAdmin)
                .build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperMsgConsumer() {
        return ScKafkaConsumerTemplate.<ScProtoQueueMsg<ToHousekeeperServiceMsg>>builder()
                .settings(kafkaSettings)
                .topic(topicService.buildTopicName(coreSettings.getHousekeeperTopic()))
                .clientId("sc-core-housekeeper-consumer-" + serviceInfoProvider.getServiceId())
                .groupId(topicService.buildTopicName("sc-core-housekeeper-consumer"))
                .decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToHousekeeperServiceMsg.parseFrom(msg.getData()), msg.getHeaders()))
                .admin(housekeeperAdmin)
                .statsService(consumerStatsService)
                .build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperReprocessingMsgProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<ToHousekeeperServiceMsg>>builder()
                .settings(kafkaSettings)
                .clientId("sc-core-housekeeper-reprocessing-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(coreSettings.getHousekeeperReprocessingTopic()))
                .admin(housekeeperReprocessingAdmin)
                .build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperReprocessingMsgConsumer() {
        return ScKafkaConsumerTemplate.<ScProtoQueueMsg<ToHousekeeperServiceMsg>>builder()
                .settings(kafkaSettings)
                .topic(topicService.buildTopicName(coreSettings.getHousekeeperReprocessingTopic()))
                .clientId("sc-core-housekeeper-reprocessing-consumer-" + serviceInfoProvider.getServiceId())
                .groupId(topicService.buildTopicName("sc-core-housekeeper-reprocessing-consumer"))
                .decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToHousekeeperServiceMsg.parseFrom(msg.getData()), msg.getHeaders()))
                .admin(housekeeperReprocessingAdmin)
                .statsService(consumerStatsService)
                .build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToEdgeMsg>> createEdgeMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToEdgeMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(edgeSettings.getTopic()));
        consumerBuilder.clientId("sc-core-edge-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-core-edge-consumer"));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToEdgeMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(edgeAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeMsg>> createEdgeMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToEdgeMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-to-edge-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(edgeSettings.getTopic()));
        requestBuilder.admin(edgeAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToEdgeNotificationMsg>> createToEdgeNotificationsMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToEdgeNotificationMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.getEdgeNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
        consumerBuilder.clientId("sc-edge-notifications-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-edge-notifications-node-" + serviceInfoProvider.getServiceId()));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToEdgeNotificationMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(notificationAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeNotificationMsg>> createEdgeNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToEdgeNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-to-edge-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.getEdgeNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToAgentNotificationMsg>> createToAgentNotificationsMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToAgentNotificationMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.getAgentNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
        consumerBuilder.clientId("sc-agent-notifications-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-agent-notifications-node-" + serviceInfoProvider.getServiceId()));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToAgentNotificationMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(notificationAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToAgentNotificationMsg>> createAgentNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToAgentNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-to-agent-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.getAgentNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<AgentBulkOperationMsg>> createAgentBulkOpsMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<AgentBulkOperationMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.getAgentBulkOpsTopic().getFullTopicName());
        consumerBuilder.clientId("sc-core-agent-bulk-ops-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-core-agent-bulk-ops"));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), AgentBulkOperationMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(agentBulkOpsAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<AgentBulkOperationMsg>> createAgentBulkOpsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<AgentBulkOperationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-agent-bulk-ops-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.getAgentBulkOpsTopic().getFullTopicName());
        requestBuilder.admin(agentBulkOpsAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> createEdgeEventMsgConsumer(TenantId tenantId, EdgeId edgeId) {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        String topic = topicService.buildEdgeEventNotificationsTopicPartitionInfo(tenantId, edgeId).getTopic();

        edgeAdmin.syncEdgeNotificationsOffsets(topicService.buildTopicName("sc-core-edge-event-consumer"), topic);

        consumerBuilder.topic(topic);
        consumerBuilder.clientId("sc-core-edge-event-consumer-" + serviceInfoProvider.getServiceId() + "-" + edgeConsumerCount.incrementAndGet());
        consumerBuilder.groupId(topic);
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToEdgeEventNotificationMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(edgeEventAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> createEdgeEventMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-edge-event-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName("edge-events"));
        requestBuilder.admin(edgeEventAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldMsg>> createToCalculatedFieldMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCalculatedFieldMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-to-calculated-field-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(calculatedFieldSettings.getEventTopic()));
        requestBuilder.admin(cfAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> createToCalculatedFieldNotificationMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-core-calculated-field-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(calculatedFieldSettings.getEventTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryEventsProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<ToEdgeQueryMsg>>builder()
                .clientId("edgeQuery-events-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(edgeQueryConfig.getEventsTopic()))
                .settings(kafkaSettings)
                .admin(edgeQueryEventsAdmin)
                .build();
    }

    @Override
    public ScQueueRequestTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> createEdgeQueryRequestTemplate() {
        var requestProducer = ScKafkaProducerTemplate.<ScProtoQueueMsg<ToEdgeQueryMsg>>builder()
                .settings(kafkaSettings)
                .clientId("edgeQuery-request-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(edgeQueryConfig.getRequestsTopic()))
                .admin(edgeQueryRequestsAdmin);

        var responseConsumer = ScKafkaConsumerTemplate.<ScProtoQueueMsg<FromEdgeQueryMsg>>builder()
                .settings(kafkaSettings)
                .topic(topicService.buildTopicName(edgeQueryConfig.getResponsesTopic() + "." + serviceInfoProvider.getServiceId()))
                .clientId("sc-core-edgeQuery-response-consumer-" + serviceInfoProvider.getServiceId())
                .groupId(topicService.buildTopicName("sc-core-edgeQuery-response-consumer-" + serviceInfoProvider.getServiceId()))
                .decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), FromEdgeQueryMsg.parseFrom(msg.getData()), msg.getHeaders()))
                .admin(edgeQueryRequestsAdmin)
                .statsService(consumerStatsService);

        return DefaultScQueueRequestTemplate.<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>>builder()
                .queueAdmin(edgeQueryRequestsAdmin)
                .requestTemplate(requestProducer.build())
                .responseTemplate(responseConsumer.build())
                .maxPendingRequests(edgeQueryConfig.getMaxPendingRequests())
                .maxRequestTimeout(edgeQueryConfig.getMaxRequestTimeout())
                .pollInterval(edgeQueryConfig.getPollInterval())
                .build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<JobStatsMsg>> createJobStatsConsumer() {
        return ScKafkaConsumerTemplate.<ScProtoQueueMsg<JobStatsMsg>>builder()
                .settings(kafkaSettings)
                .topic(topicService.buildTopicName(tasksQueueConfig.getStatsTopic()))
                .clientId("job-stats-consumer-" + serviceInfoProvider.getServiceId())
                .groupId(topicService.buildTopicName("job-stats-consumer-group"))
                .decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), JobStatsMsg.parseFrom(msg.getData()), msg.getHeaders()))
                .admin(tasksAdmin)
                .statsService(consumerStatsService)
                .build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToScReportNotificationMsg>> createScReportNotificationsMsgProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<ToScReportNotificationMsg>>builder()
                .clientId("to-report-notifications-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.getNotificationsTopic(ServiceType.SC_REPORT, serviceInfoProvider.getServiceId()).getFullTopicName())
                .settings(kafkaSettings)
                .admin(notificationAdmin)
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
        if (jsExecutorRequestAdmin != null) {
            jsExecutorRequestAdmin.destroy();
        }
        if (jsExecutorResponseAdmin != null) {
            jsExecutorResponseAdmin.destroy();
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
        if (fwUpdatesAdmin != null) {
            fwUpdatesAdmin.destroy();
        }
        if (vcAdmin != null) {
            vcAdmin.destroy();
        }
        if (integrationApiRequestAdmin != null) {
            integrationApiRequestAdmin.destroy();
        }
        if (integrationApiResponseAdmin != null) {
            integrationApiResponseAdmin.destroy();
        }
        if (cfAdmin != null) {
            cfAdmin.destroy();
        }
    }

}
