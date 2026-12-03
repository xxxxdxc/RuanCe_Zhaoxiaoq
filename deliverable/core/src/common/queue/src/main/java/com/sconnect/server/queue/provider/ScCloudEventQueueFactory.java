// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.provider;

import com.sconnect.server.gen.transport.TransportProtos.ToCloudEventMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

/**
 * Creates the queue clients used by the cloud event storage backends.
 */
public interface ScCloudEventQueueFactory {

    ScQueueConsumer<ScProtoQueueMsg<ToCloudEventMsg>> createCloudEventMsgConsumer();

    ScQueueProducer<ScProtoQueueMsg<ToCloudEventMsg>> createCloudEventMsgProducer();

    ScQueueConsumer<ScProtoQueueMsg<ToCloudEventMsg>> createCloudEventTSMsgConsumer();

    ScQueueProducer<ScProtoQueueMsg<ToCloudEventMsg>> createCloudEventTSMsgProducer();

}
