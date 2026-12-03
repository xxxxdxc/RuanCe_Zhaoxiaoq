// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.queue.provider;

import com.sconnect.server.gen.integration.IntegrationApiRequestMsg;
import com.sconnect.server.gen.integration.IntegrationApiResponseMsg;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.ScQueueRequestTemplate;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

/**
 * Responsible for initialization of various Producers and Consumers used by SConnect Integration Executor Node.
 * Implementation Depends on the queue queue.type from yml or SC_QUEUE_TYPE environment variable
 */
public interface ScIntegrationExecutorQueueFactory extends ScCoreIntegrationExecutorQueueFactory, HousekeeperClientQueueFactory {

    ScQueueProducer<ScProtoQueueMsg<ToCoreIntegrationMsg>> createScCoreIntegrationMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> createScCoreNotificationMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createRuleEngineMsgProducer();

    ScQueueRequestTemplate<ScProtoQueueMsg<IntegrationApiRequestMsg>, ScProtoQueueMsg<IntegrationApiResponseMsg>> createIntegrationApiRequestTemplate();

}
