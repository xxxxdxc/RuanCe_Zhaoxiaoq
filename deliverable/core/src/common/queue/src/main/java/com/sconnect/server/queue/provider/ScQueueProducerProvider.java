// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.provider;

import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.AgentBulkOperationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToAgentNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeEventNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToHousekeeperServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToScReportNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToUsageStatsServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToVersionControlServiceMsg;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

/**
 * Responsible for providing various Producers to other services.
 */
public interface ScQueueProducerProvider {

    /**
     * Used to push messages to instances of SConnect Transport Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToTransportMsg>> getTransportNotificationsMsgProducer();

    /**
     * Used to push messages to instances of SConnect RuleEngine Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> getRuleEngineMsgProducer();

    /**
     * Used to push notifications to instances of SConnect RuleEngine Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> getRuleEngineNotificationsMsgProducer();

    /**
     * Used to push messages to other instances of SConnect Core Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> getScCoreMsgProducer();

    /**
     * Used to push messages to other instances of SConnect Core Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToCoreIntegrationMsg>> getScCoreIntegrationMsgProducer();

    /**
     * Used to push messages to other instances of SConnect Core Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> getScCoreNotificationsMsgProducer();

    /**
     * Used to push notification messages to instances of SConnect Integration Executor Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> getScIntegrationExecutorNotificationsMsgProducer();

    /**
     * Used to push downlink messages to instances of SConnect Integration Executor Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> getScIntegrationExecutorDownlinkMsgProducer();

    /**
     * Used to push messages to other instances of SConnect Core Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> getScUsageStatsMsgProducer();

    /**
     * Used to push messages to other instances of SConnect Core Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToVersionControlServiceMsg>> getScVersionControlMsgProducer();

    /**
     * Used to push messages to instances of SConnect RuleEngine Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> getIntegrationRuleEngineMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> getHousekeeperMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToEdgeMsg>> getScEdgeMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToEdgeNotificationMsg>> getScEdgeNotificationsMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> getScEdgeEventsMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToAgentNotificationMsg>> getScAgentNotificationsMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<AgentBulkOperationMsg>> getScAgentBulkOpsMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldMsg>> getCalculatedFieldsMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> getCalculatedFieldsNotificationsMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToScReportNotificationMsg>> getScReportNotificationsMsgProducer();

}
