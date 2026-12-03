// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.provider;

import com.sconnect.server.common.data.queue.Queue;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.js.JsInvokeProtos;
import com.sconnect.server.gen.transport.TransportProtos.AgentBulkOperationMsg;
import com.sconnect.server.gen.transport.TransportProtos.CalculatedFieldStateProto;
import com.sconnect.server.gen.transport.TransportProtos.ToAgentNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeEventNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToOtaPackageStateServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToScReportNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.ScQueueRequestTemplate;
import com.sconnect.server.queue.common.ScProtoJsQueueMsg;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

/**
 * Responsible for initialization of various Producers and Consumers used by SConnect Core Node.
 * Implementation Depends on the queue queue.type from yml or SC_QUEUE_TYPE environment variable
 */
public interface ScRuleEngineQueueFactory extends ScUsageStatsClientQueueFactory, HousekeeperClientQueueFactory, EdgeQueryClientQueueFactory {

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

    ScQueueProducer<ScProtoQueueMsg<ToEdgeMsg>> createEdgeMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToEdgeNotificationMsg>> createEdgeNotificationsMsgProducer();

    default ScQueueProducer<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> createEdgeEventMsgProducer() {
        return null;
    }

    ScQueueProducer<ScProtoQueueMsg<ToAgentNotificationMsg>> createAgentNotificationsMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<AgentBulkOperationMsg>> createAgentBulkOpsMsgProducer();

    /**
     * Used to push downlink messages to instances of SConnect Integration Executor
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> createIntegrationExecutorDownlinkMsgProducer();

    /**
     * Used to push notifications to instances of SConnect Integration Executor
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> createIntegrationExecutorNotificationsMsgProducer();

    /**
     * Used to consume messages about firmware update notifications to SConnect Core Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToOtaPackageStateServiceMsg>> createToOtaPackageStateServiceMsgProducer();

    /**
     * Used to consume messages by SConnect Rule Engine Service
     *
     * @param configuration
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<ToRuleEngineMsg>> createToRuleEngineMsgConsumer(Queue configuration);

    /**
     * Used to consume messages by SConnect Rule Engine Service
     * Intended usage for consumer per partition strategy
     *
     * @param configuration
     * @param partitionId   as a suffix for consumer name
     * @return ScQueueConsumer
     */
    default ScQueueConsumer<ScProtoQueueMsg<ToRuleEngineMsg>> createToRuleEngineMsgConsumer(Queue configuration, Integer partitionId) {
        return createToRuleEngineMsgConsumer(configuration);
    }

    /**
     * Used to consume high priority messages by SConnect Rule Engine Service
     *
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> createToRuleEngineNotificationsMsgConsumer();

    ScQueueRequestTemplate<ScProtoJsQueueMsg<JsInvokeProtos.RemoteJsRequest>, ScProtoQueueMsg<JsInvokeProtos.RemoteJsResponse>> createRemoteJsRequestTemplate();

    ScQueueConsumer<ScProtoQueueMsg<ToCalculatedFieldMsg>> createToCalculatedFieldMsgConsumer(TopicPartitionInfo tpi);

    ScQueueAdmin getCalculatedFieldQueueAdmin();

    ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldMsg>> createToCalculatedFieldMsgProducer();

    ScQueueConsumer<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> createToCalculatedFieldNotificationMsgConsumer();

    ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> createToCalculatedFieldNotificationMsgProducer();

    ScQueueConsumer<ScProtoQueueMsg<CalculatedFieldStateProto>> createCalculatedFieldStateConsumer();

    ScQueueProducer<ScProtoQueueMsg<CalculatedFieldStateProto>> createCalculatedFieldStateProducer();

    ScQueueProducer<ScProtoQueueMsg<ToScReportNotificationMsg>> createScReportNotificationsMsgProducer();

}
