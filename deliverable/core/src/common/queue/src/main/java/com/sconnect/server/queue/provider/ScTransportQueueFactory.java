// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.provider;

import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.gen.transport.TransportProtos.TransportApiRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.TransportApiResponseMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.ScQueueRequestTemplate;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

public interface ScTransportQueueFactory extends ScUsageStatsClientQueueFactory, HousekeeperClientQueueFactory {

    ScQueueRequestTemplate<ScProtoQueueMsg<TransportApiRequestMsg>, ScProtoQueueMsg<TransportApiResponseMsg>> createTransportApiRequestTemplate();

    ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> createRuleEngineMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> createScCoreMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> createScCoreNotificationsMsgProducer();

    ScQueueConsumer<ScProtoQueueMsg<ToTransportMsg>> createTransportNotificationsConsumer();

}
