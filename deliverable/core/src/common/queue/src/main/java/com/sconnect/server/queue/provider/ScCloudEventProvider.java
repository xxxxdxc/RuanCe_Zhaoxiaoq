// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.provider;

import com.sconnect.server.gen.transport.TransportProtos.ToCloudEventMsg;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

/**
 * Provides the producers used to publish cloud events and cloud event telemetry.
 */
public interface ScCloudEventProvider {

    ScQueueProducer<ScProtoQueueMsg<ToCloudEventMsg>> getCloudEventMsgProducer();

    ScQueueProducer<ScProtoQueueMsg<ToCloudEventMsg>> getCloudEventTSMsgProducer();

}
