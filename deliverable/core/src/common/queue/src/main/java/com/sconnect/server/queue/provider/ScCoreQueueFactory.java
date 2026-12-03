// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.provider;

import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.integration.IntegrationApiRequestMsg;
import com.sconnect.server.gen.integration.IntegrationApiResponseMsg;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.js.JsInvokeProtos;
import com.sconnect.server.gen.transport.TransportProtos.AgentBulkOperationMsg;
import com.sconnect.server.gen.transport.TransportProtos.JobStatsMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToAgentNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeEventNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeNotificationMsg;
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
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.ScQueueRequestTemplate;
import com.sconnect.server.queue.common.ScProtoJsQueueMsg;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

/**
 * Responsible for initialization of various Producers and Consumers used by SConnect Core Node.
 * Implementation Depends on the queue queue.type from yml or SC_QUEUE_TYPE environment variable
 */
public interface ScCoreQueueFactory extends ScCoreIntegrationExecutorQueueFactory, HousekeeperClientQueueFactory, EdgeQueryClientQueueFactory {

    /**
     * Used to push messages to instances of SConnect Transport Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToTransportMsg>> createTransportNotificationsMsgProducer();

    /**
     * Used to push messages to instances of SConnect RuleEngine Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createRuleEngineMsgProducer();

    /**
     * Used to push notifications to instances of SConnect RuleEngine Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> createRuleEngineNotificationsMsgProducer();

    /**
     * Used to push messages to other instances of SConnect Core Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> createScCoreMsgProducer();

    /**
     * Used to push notifications to other instances of SConnect Core Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> createScCoreNotificationsMsgProducer();

    /**
     * Used to push notifications to instances of SConnect Integration Executor
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> createIntegrationExecutorNotificationsMsgProducer();

    /**
     * Used to push downlink messages to instances of SConnect Integration Executor
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> createIntegrationExecutorDownlinkMsgProducer();

    /**
     * Used to consume messages by SConnect Core Service
     *
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<ToCoreMsg>> createToCoreMsgConsumer();

    /**
     * Used to consume messages about usage statistics by SConnect Core Service
     *
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> createToUsageStatsServiceMsgConsumer();

    /**
     * Used to consume messages about firmware update notifications by SConnect Core Service
     *
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> createToOtaPackageStateServiceMsgConsumer();

    /**
     * Used to consume messages about firmware update notifications by SConnect Core Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> createToOtaPackageStateServiceMsgProducer();

    /**
     * Used to consume high priority messages by SConnect Core Service
     *
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<ToCoreNotificationMsg>> createToCoreNotificationsMsgConsumer();

    /**
     * Used to consume messages from integration executed by SConnect Core Service
     *
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<ToCoreIntegrationMsg>> createToCoreIntegrationMsgConsumer();

    /**
     * Used to consume Transport API Calls
     *
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<TransportApiRequestMsg>> createTransportApiRequestConsumer();

    /**
     * Used to push replies to Transport API Calls
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<TransportApiResponseMsg>> createTransportApiResponseProducer();

    ScQueueRequestTemplate<ScProtoJsQueueMsg<JsInvokeProtos.RemoteJsRequest>, ScProtoQueueMsg<JsInvokeProtos.RemoteJsResponse>> createRemoteJsRequestTemplate();

    /**
     * Used to push messages to instances of SConnect Version Control Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToVersionControlServiceMsg>> createVersionControlMsgProducer();

    /**
     * Used to consume Integration API Calls
     *
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<IntegrationApiRequestMsg>> createIntegrationApiRequestConsumer();

    /**
     * Used to push replies to Integration API Calls
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<IntegrationApiResponseMsg>> createIntegrationApiResponseProducer();

    /**
     * Used to push messages to instances of SConnect RuleEngine Service
     *
     * @return
     */
    default ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createIntegrationRuleEngineMsgProducer() {
        return createRuleEngineMsgProducer();
    }

    ScQueueConsumer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperMsgConsumer();

    ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperReprocessingMsgProducer();

    ScQueueConsumer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperReprocessingMsgConsumer();

    ScQueueConsumer<ScProtoQueueMsg<ToEdgeMsg>> createEdgeMsgConsumer();

    ScQueueProducer<ScProtoQueueMsg<ToEdgeMsg>> createEdgeMsgProducer();

    ScQueueConsumer<ScProtoQueueMsg<ToEdgeNotificationMsg>> createToEdgeNotificationsMsgConsumer();

    ScQueueProducer<ScProtoQueueMsg<ToEdgeNotificationMsg>> createEdgeNotificationsMsgProducer();

    default ScQueueConsumer<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> createEdgeEventMsgConsumer(TenantId tenantId, EdgeId edgeId) {
        return null;
    }

    default ScQueueProducer<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> createEdgeEventMsgProducer() {
        return null;
    }

    ScQueueConsumer<ScProtoQueueMsg<ToAgentNotificationMsg>> createToAgentNotificationsMsgConsumer();

    ScQueueProducer<ScProtoQueueMsg<ToAgentNotificationMsg>> createAgentNotificationsMsgProducer();

    ScQueueConsumer<ScProtoQueueMsg<AgentBulkOperationMsg>> createAgentBulkOpsMsgConsumer();

    ScQueueProducer<ScProtoQueueMsg<AgentBulkOperationMsg>> createAgentBulkOpsMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldMsg>> createToCalculatedFieldMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> createToCalculatedFieldNotificationMsgProducer();

    ScQueueConsumer<ScProtoQueueMsg<JobStatsMsg>> createJobStatsConsumer();

    ScQueueProducer<ScProtoQueueMsg<ToScReportNotificationMsg>> createScReportNotificationsMsgProducer();

}
