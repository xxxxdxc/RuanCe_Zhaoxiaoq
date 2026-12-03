// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.provider;

import com.google.protobuf.util.JsonFormat;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.queue.Queue;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.js.JsInvokeProtos;
import com.sconnect.server.gen.transport.TransportProtos.AgentBulkOperationMsg;
import com.sconnect.server.gen.transport.TransportProtos.CalculatedFieldStateProto;
import com.sconnect.server.gen.transport.TransportProtos.FromEdgeQueryMsg;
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
import com.sconnect.server.queue.kafka.KafkaAdmin;
import com.sconnect.server.queue.kafka.ScKafkaAdmin;
import com.sconnect.server.queue.kafka.ScKafkaConsumerStatsService;
import com.sconnect.server.queue.kafka.ScKafkaConsumerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaProducerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaSettings;
import com.sconnect.server.queue.kafka.ScKafkaTopicConfigs;
import com.sconnect.server.queue.settings.ScQueueCalculatedFieldSettings;
import com.sconnect.server.queue.settings.ScQueueCoreSettings;
import com.sconnect.server.queue.settings.ScQueueEdgeSettings;
import com.sconnect.server.queue.settings.ScQueueIntegrationExecutorSettings;
import com.sconnect.server.queue.settings.ScQueueRemoteJsInvokeSettings;
import com.sconnect.server.queue.settings.ScQueueRuleEngineSettings;
import com.sconnect.server.queue.settings.ScQueueTransportNotificationSettings;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Component
@ConditionalOnExpression("'${queue.type:null}'=='kafka' && '${service.type:null}'=='" + ScServiceTypes.RULE_ENGINE + "'")
public class KafkaScRuleEngineQueueFactory implements ScRuleEngineQueueFactory {

    private final TopicService topicService;
    private final ScKafkaSettings kafkaSettings;
    private final KafkaAdmin kafkaAdmin;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScQueueCoreSettings coreSettings;
    private final ScQueueRuleEngineSettings ruleEngineSettings;
    private final ScQueueRemoteJsInvokeSettings jsInvokeSettings;
    private final ScKafkaConsumerStatsService consumerStatsService;
    private final ScQueueTransportNotificationSettings transportNotificationSettings;
    private final ScQueueIntegrationExecutorSettings integrationExecutorSettings;
    private final ScQueueEdgeSettings edgeSettings;
    private final ScQueueCalculatedFieldSettings calculatedFieldSettings;
    private final EdgeQueryConfig edgeQueryConfig;

    private final ScQueueAdmin coreAdmin;
    private final ScKafkaAdmin ruleEngineAdmin;
    private final ScQueueAdmin jsExecutorRequestAdmin;
    private final ScQueueAdmin jsExecutorResponseAdmin;
    private final ScQueueAdmin notificationAdmin;
    private final ScQueueAdmin fwUpdatesAdmin;
    private final ScQueueAdmin housekeeperAdmin;
    private final ScQueueAdmin edgeAdmin;
    private final ScQueueAdmin edgeEventAdmin;
    private final ScQueueAdmin cfAdmin;
    private final ScQueueAdmin cfStateAdmin;
    private final ScQueueAdmin edgeQueryEventsAdmin;
    private final ScQueueAdmin agentBulkOpsAdmin;
    private final AtomicLong consumerCount = new AtomicLong();

    public KafkaScRuleEngineQueueFactory(TopicService topicService, ScKafkaSettings kafkaSettings,
                                         KafkaAdmin kafkaAdmin,
                                         ScServiceInfoProvider serviceInfoProvider,
                                         ScQueueCoreSettings coreSettings,
                                         ScQueueRuleEngineSettings ruleEngineSettings,
                                         ScQueueRemoteJsInvokeSettings jsInvokeSettings,
                                         ScKafkaConsumerStatsService consumerStatsService,
                                         ScQueueTransportNotificationSettings transportNotificationSettings,
                                         ScQueueIntegrationExecutorSettings integrationExecutorSettings,
                                         ScQueueEdgeSettings edgeSettings,
                                         ScQueueCalculatedFieldSettings calculatedFieldSettings,
                                         EdgeQueryConfig edgeQueryConfig,
                                         ScKafkaTopicConfigs kafkaTopicConfigs) {
        this.topicService = topicService;
        this.kafkaSettings = kafkaSettings;
        this.kafkaAdmin = kafkaAdmin;
        this.serviceInfoProvider = serviceInfoProvider;
        this.coreSettings = coreSettings;
        this.ruleEngineSettings = ruleEngineSettings;
        this.jsInvokeSettings = jsInvokeSettings;
        this.consumerStatsService = consumerStatsService;
        this.transportNotificationSettings = transportNotificationSettings;
        this.integrationExecutorSettings = integrationExecutorSettings;
        this.edgeSettings = edgeSettings;
        this.calculatedFieldSettings = calculatedFieldSettings;
        this.edgeQueryConfig = edgeQueryConfig;

        this.coreAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getCoreConfigs());
        this.ruleEngineAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getRuleEngineConfigs());
        this.jsExecutorRequestAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getJsExecutorRequestConfigs());
        this.jsExecutorResponseAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getJsExecutorResponseConfigs());
        this.notificationAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getNotificationsConfigs());
        this.fwUpdatesAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getFwUpdatesConfigs());
        this.housekeeperAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getHousekeeperConfigs());
        this.edgeAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getEdgeConfigs());
        this.edgeEventAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getEdgeEventConfigs());
        this.cfAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getCalculatedFieldConfigs());
        this.cfStateAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getCalculatedFieldStateConfigs());
        this.edgeQueryEventsAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getEdgeQueryEventsConfigs());
        this.agentBulkOpsAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getAgentBulkOpsConfigs());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToTransportMsg>> createTransportNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToTransportMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-transport-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(transportNotificationSettings.getNotificationsTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> createIntegrationExecutorNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-ie-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(integrationExecutorSettings.getNotificationsTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createRuleEngineMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToRuleEngineMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-to-rule-engine-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(ruleEngineSettings.getTopic()));
        requestBuilder.admin(ruleEngineAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> createRuleEngineNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-to-rule-engine-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(ruleEngineSettings.getTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> createScCoreMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCoreMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-to-core-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getTopic()));
        requestBuilder.admin(coreAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> createToOtaPackageStateServiceMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-ota-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getOtaPackageTopic()));
        requestBuilder.admin(fwUpdatesAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> createScCoreNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCoreNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-to-core-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeMsg>> createEdgeMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToEdgeMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-to-edge-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(edgeSettings.getTopic()));
        requestBuilder.admin(edgeAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> createIntegrationExecutorDownlinkMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-to-ie-downlinks-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(integrationExecutorSettings.getDownlinkTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeNotificationMsg>> createEdgeNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToEdgeNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-to-edge-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.getEdgeNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> createEdgeEventMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-edge-event-" + serviceInfoProvider.getServiceId());
        requestBuilder.admin(edgeEventAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToAgentNotificationMsg>> createAgentNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToAgentNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-to-agent-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.getAgentNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<AgentBulkOperationMsg>> createAgentBulkOpsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<AgentBulkOperationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-agent-bulk-ops-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.getAgentBulkOpsTopic().getFullTopicName());
        requestBuilder.admin(agentBulkOpsAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToRuleEngineMsg>> createToRuleEngineMsgConsumer(Queue configuration) {
        throw new UnsupportedOperationException("Rule engine consumer should use a partitionId");
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToRuleEngineMsg>> createToRuleEngineMsgConsumer(Queue configuration, Integer partitionId) {
        String queueName = configuration.getName();
        String groupId = topicService.buildConsumerGroupId("re-", configuration.getTenantId(), queueName, partitionId);

        kafkaAdmin.syncOffsets(topicService.buildConsumerGroupId("re-", configuration.getTenantId(), queueName, null), // the fat groupId
                groupId, partitionId);

        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToRuleEngineMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(configuration.getTopic()));
        consumerBuilder.clientId("re-" + queueName + "-consumer-" + serviceInfoProvider.getServiceId() + "-" + consumerCount.incrementAndGet());
        consumerBuilder.groupId(groupId);
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToRuleEngineMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(ruleEngineAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> createToRuleEngineNotificationsMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.getNotificationsTopic(ServiceType.SC_RULE_ENGINE, serviceInfoProvider.getServiceId()).getFullTopicName());
        consumerBuilder.clientId("sc-rule-engine-notifications-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-rule-engine-notifications-node-") + serviceInfoProvider.getServiceId());
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToRuleEngineNotificationMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(notificationAdmin);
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
    public ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> createToUsageStatsServiceMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToUsageStatsServiceMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-us-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getUsageStatsTopic()));
        requestBuilder.admin(coreAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperMsgProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<ToHousekeeperServiceMsg>>builder()
                .settings(kafkaSettings)
                .clientId("sc-rule-engine-housekeeper-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(coreSettings.getHousekeeperTopic()))
                .admin(housekeeperAdmin)
                .build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToCalculatedFieldMsg>> createToCalculatedFieldMsgConsumer(TopicPartitionInfo tpi) {
        String queueName = DataConstants.CF_QUEUE_NAME;
        if (tpi == null) {
            throw new IllegalArgumentException("TopicPartitionInfo is required.");
        }
        TenantId tenantId = tpi.getTenantId().orElse(TenantId.SYS_TENANT_ID);
        Integer partitionId = tpi.getPartition().orElseThrow(() -> new IllegalArgumentException("PartitionId is required."));
        String groupId = topicService.buildConsumerGroupId("cf-", tenantId, queueName, partitionId);

        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToCalculatedFieldMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(calculatedFieldSettings.getEventTopic()));
        consumerBuilder.clientId("cf-" + queueName + "-consumer-" + serviceInfoProvider.getServiceId() + "-" + consumerCount.incrementAndGet());
        consumerBuilder.groupId(groupId);
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToCalculatedFieldMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(cfAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueAdmin getCalculatedFieldQueueAdmin() {
        return cfAdmin;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldMsg>> createToCalculatedFieldMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCalculatedFieldMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-rule-engine-to-calculated-field-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(calculatedFieldSettings.getEventTopic()));
        requestBuilder.admin(cfAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> createToCalculatedFieldNotificationMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.getCalculatedFieldNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
        consumerBuilder.clientId("sc-calculated-field-notifications-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-calculated-field-notifications-node-") + serviceInfoProvider.getServiceId());
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToCalculatedFieldNotificationMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(notificationAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> createToCalculatedFieldNotificationMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-calculated-field-notifications-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.getCalculatedFieldNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<CalculatedFieldStateProto>> createCalculatedFieldStateConsumer() {
        return ScKafkaConsumerTemplate.<ScProtoQueueMsg<CalculatedFieldStateProto>>builder()
                .settings(kafkaSettings)
                .topic(topicService.buildTopicName(calculatedFieldSettings.getStateTopic()))
                .readFromBeginning(true)
                .stopWhenRead(true)
                .clientId("sc-rule-engine-calculated-field-state-consumer-" + serviceInfoProvider.getServiceId() + "-" + consumerCount.incrementAndGet())
                .groupId(null) // not using consumer group management
                .decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), msg.getData() != null ? CalculatedFieldStateProto.parseFrom(msg.getData()) : null, msg.getHeaders()))
                .admin(cfStateAdmin)
                .statsService(consumerStatsService)
                .build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<CalculatedFieldStateProto>> createCalculatedFieldStateProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<CalculatedFieldStateProto>>builder()
                .settings(kafkaSettings)
                .clientId("sc-rule-engine-to-calculated-field-state-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(calculatedFieldSettings.getEventTopic()))
                .admin(cfStateAdmin)
                .build();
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
        throw new UnsupportedOperationException();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToScReportNotificationMsg>> createScReportNotificationsMsgProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<ToScReportNotificationMsg>>builder()
                .clientId("sc-rule-engine-to-report-notifications-" + serviceInfoProvider.getServiceId())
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
        if (notificationAdmin != null) {
            notificationAdmin.destroy();
        }
        if (fwUpdatesAdmin != null) {
            fwUpdatesAdmin.destroy();
        }
        if (cfAdmin != null) {
            cfAdmin.destroy();
        }
    }

}
