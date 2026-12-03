// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.provider;

import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToVersionControlServiceMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

/**
 * Responsible for initialization of various Producers and Consumers used by SConnect Version Control Node.
 * Implementation Depends on the queue queue.type from yml or SC_QUEUE_TYPE environment variable
 */
public interface ScVersionControlQueueFactory extends ScUsageStatsClientQueueFactory, HousekeeperClientQueueFactory {

    /**
     * Used to push notifications to other instances of SConnect Core Service
     *
     * @return
     */
    ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> createScCoreNotificationsMsgProducer();

    /**
     * Used to consume messages from SConnect Core Service
     *
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<ToVersionControlServiceMsg>> createToVersionControlMsgConsumer();

}
