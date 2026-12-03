// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.provider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.data.queue.Queue;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.gen.integration.IntegrationApiRequestMsg;
import com.sconnect.server.gen.integration.IntegrationApiResponseMsg;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.js.JsInvokeProtos;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.AgentBulkOperationMsg;
import com.sconnect.server.gen.transport.TransportProtos.CalculatedFieldStateProto;
import com.sconnect.server.gen.transport.TransportProtos.FromEdgeQueryMsg;
import com.sconnect.server.gen.transport.TransportProtos.JobStatsMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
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
import com.sconnect.server.queue.memory.InMemoryStorage;
import com.sconnect.server.queue.memory.InMemoryScQueueConsumer;
import com.sconnect.server.queue.memory.InMemoryScQueueProducer;
import com.sconnect.server.queue.settings.TasksQueueConfig;
import com.sconnect.server.queue.settings.ScQueueCalculatedFieldSettings;
import com.sconnect.server.queue.settings.ScQueueCoreSettings;
import com.sconnect.server.queue.settings.ScQueueEdgeSettings;
import com.sconnect.server.queue.settings.ScQueueIntegrationApiSettings;
import com.sconnect.server.queue.settings.ScQueueIntegrationExecutorSettings;
import com.sconnect.server.queue.settings.ScQueueRuleEngineSettings;
import com.sconnect.server.queue.settings.ScQueueTransportApiSettings;
import com.sconnect.server.queue.settings.ScQueueTransportNotificationSettings;
import com.sconnect.server.queue.settings.ScQueueVersionControlSettings;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Slf4j
@Component
@ConditionalOnExpression("'${queue.type:null}'=='in-memory' && '${service.type:null}'=='" + ScServiceTypes.MONOLITH + "'")
@RequiredArgsConstructor
public class InMemoryMonolithQueueFactory implements ScCoreQueueFactory, ScRuleEngineQueueFactory, ScVersionControlQueueFactory {

    private static final String NOT_IMPLEMENTED = "Not Implemented! Should not be used by in-memory queue!";

    private final TopicService topicService;
    private final ScQueueCoreSettings coreSettings;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScQueueAdmin queueAdmin;
    private final ScQueueRuleEngineSettings ruleEngineSettings;
    private final ScQueueVersionControlSettings vcSettings;
    private final ScQueueTransportApiSettings transportApiSettings;
    private final ScQueueTransportNotificationSettings transportNotificationSettings;
    private final ScQueueEdgeSettings edgeSettings;
    private final ScQueueIntegrationExecutorSettings integrationExecutorSettings;
    private final ScQueueIntegrationApiSettings integrationApiSettings;
    private final ScQueueCalculatedFieldSettings calculatedFieldSettings;
    private final EdgeQueryConfig edgeQueryConfig;
    private final TasksQueueConfig tasksQueueConfig;
    private final InMemoryStorage storage;

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToTransportMsg>> createTransportNotificationsMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(transportNotificationSettings.getNotificationsTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToRuleEngineMsg>> createRuleEngineMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(ruleEngineSettings.getTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToRuleEngineNotificationMsg>> createRuleEngineNotificationsMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(ruleEngineSettings.getTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCoreMsg>> createScCoreMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(coreSettings.getTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCoreNotificationMsg>> createScCoreNotificationsMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.getNotificationsTopic(ServiceType.SC_CORE, serviceInfoProvider.getServiceId()).getFullTopicName());
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToVersionControlServiceMsg>> createToVersionControlMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(vcSettings.getTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToRuleEngineMsg>> createToRuleEngineMsgConsumer(Queue configuration) {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(configuration.getTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToRuleEngineNotificationMsg>> createToRuleEngineNotificationsMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.getNotificationsTopic(ServiceType.SC_RULE_ENGINE, serviceInfoProvider.getServiceId()).getFullTopicName());
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToCoreMsg>> createToCoreMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(coreSettings.getTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToCoreNotificationMsg>> createToCoreNotificationsMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.getNotificationsTopic(ServiceType.SC_CORE, serviceInfoProvider.getServiceId()).getFullTopicName());
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToCoreIntegrationMsg>> createToCoreIntegrationMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(integrationExecutorSettings.getUplinkTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.TransportApiRequestMsg>> createTransportApiRequestConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(transportApiSettings.getRequestsTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.TransportApiResponseMsg>> createTransportApiResponseProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(transportApiSettings.getResponsesTopic()));
    }

    @Override
    public ScQueueRequestTemplate<ScProtoJsQueueMsg<JsInvokeProtos.RemoteJsRequest>, ScProtoQueueMsg<JsInvokeProtos.RemoteJsResponse>> createRemoteJsRequestTemplate() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToCalculatedFieldMsg>> createToCalculatedFieldMsgConsumer(TopicPartitionInfo tpi) {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(calculatedFieldSettings.getEventTopic()));
    }

    @Override
    public ScQueueAdmin getCalculatedFieldQueueAdmin() {
        return queueAdmin;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCalculatedFieldMsg>> createToCalculatedFieldMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(calculatedFieldSettings.getEventTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToCalculatedFieldNotificationMsg>> createToCalculatedFieldNotificationMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.getCalculatedFieldNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<CalculatedFieldStateProto>> createCalculatedFieldStateConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(calculatedFieldSettings.getStateTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<CalculatedFieldStateProto>> createCalculatedFieldStateProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(calculatedFieldSettings.getStateTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToUsageStatsServiceMsg>> createToUsageStatsServiceMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(coreSettings.getUsageStatsTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToOtaPackageStateServiceMsg>> createToOtaPackageStateServiceMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(coreSettings.getOtaPackageTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToOtaPackageStateServiceMsg>> createToOtaPackageStateServiceMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(coreSettings.getOtaPackageTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToUsageStatsServiceMsg>> createToUsageStatsServiceMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(coreSettings.getUsageStatsTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<IntegrationApiRequestMsg>> createIntegrationApiRequestConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(integrationApiSettings.getRequestsTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<IntegrationApiResponseMsg>> createIntegrationApiResponseProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(integrationApiSettings.getResponsesTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> createToIntegrationExecutorNotificationsMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.getNotificationsTopic(ServiceType.SC_INTEGRATION_EXECUTOR, serviceInfoProvider.getServiceId()).getFullTopicName());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> createIntegrationExecutorNotificationsMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(integrationExecutorSettings.getNotificationsTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> createToIntegrationExecutorDownlinkMsgConsumer(IntegrationType integrationType) {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(integrationExecutorSettings.getIntegrationDownlinkTopic(integrationType)));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> createIntegrationExecutorDownlinkMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(integrationExecutorSettings.getDownlinkTopic()));
    }


    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToVersionControlServiceMsg>> createVersionControlMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(vcSettings.getTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToHousekeeperServiceMsg>> createHousekeeperMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(coreSettings.getHousekeeperTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToHousekeeperServiceMsg>> createHousekeeperMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(coreSettings.getHousekeeperTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToHousekeeperServiceMsg>> createHousekeeperReprocessingMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(coreSettings.getHousekeeperReprocessingTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToHousekeeperServiceMsg>> createHousekeeperReprocessingMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(coreSettings.getHousekeeperReprocessingTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToEdgeMsg>> createEdgeMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.buildTopicName(edgeSettings.getTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToEdgeMsg>> createEdgeMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(edgeSettings.getTopic()));
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToEdgeNotificationMsg>> createToEdgeNotificationsMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.getEdgeNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToEdgeNotificationMsg>> createEdgeNotificationsMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.getEdgeNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToAgentNotificationMsg>> createToAgentNotificationsMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.getAgentNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToAgentNotificationMsg>> createAgentNotificationsMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.getAgentNotificationsTopic(serviceInfoProvider.getServiceId()).getFullTopicName());
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<AgentBulkOperationMsg>> createAgentBulkOpsMsgConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.getAgentBulkOpsTopic().getFullTopicName());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<AgentBulkOperationMsg>> createAgentBulkOpsMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.getAgentBulkOpsTopic().getFullTopicName());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToEdgeEventNotificationMsg>> createEdgeEventMsgProducer() {
        return null;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCalculatedFieldNotificationMsg>> createToCalculatedFieldNotificationMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.buildTopicName(calculatedFieldSettings.getEventTopic()));
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryEventsProducer() {
        return new InMemoryScQueueProducer<>(storage, edgeQueryConfig.getEventsTopic());
    }

    @Override
    public ScQueueRequestTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> createEdgeQueryRequestTemplate() {
        ScQueueProducer<ScProtoQueueMsg<ToEdgeQueryMsg>> requestProducer = new InMemoryScQueueProducer<>(storage, edgeQueryConfig.getRequestsTopic());
        ScQueueConsumer<ScProtoQueueMsg<FromEdgeQueryMsg>> responseConsumer = new InMemoryScQueueConsumer<>(storage, edgeQueryConfig.getResponsesTopic());

        return DefaultScQueueRequestTemplate.<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>>builder()
                .queueAdmin(queueAdmin)
                .requestTemplate(requestProducer)
                .responseTemplate(responseConsumer)
                .maxPendingRequests(edgeQueryConfig.getMaxPendingRequests())
                .maxRequestTimeout(edgeQueryConfig.getMaxRequestTimeout())
                .pollInterval(edgeQueryConfig.getPollInterval())
                .build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<JobStatsMsg>> createJobStatsConsumer() {
        return new InMemoryScQueueConsumer<>(storage, tasksQueueConfig.getStatsTopic());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToScReportNotificationMsg>> createScReportNotificationsMsgProducer() {
        return new InMemoryScQueueProducer<>(storage, topicService.getNotificationsTopic(ServiceType.SC_REPORT, serviceInfoProvider.getServiceId()).getFullTopicName());
    }

    @Scheduled(fixedRateString = "${queue.in_memory.stats.print-interval-ms:60000}")
    private void printInMemoryStats() {
        storage.printStats();
    }
}
