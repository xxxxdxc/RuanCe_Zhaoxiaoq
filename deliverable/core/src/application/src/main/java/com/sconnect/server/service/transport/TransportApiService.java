// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.transport;

import com.sconnect.server.gen.transport.TransportProtos.TransportApiRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.TransportApiResponseMsg;
import com.sconnect.server.queue.ScQueueHandler;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

/**
 * Created by ashvayka on 05.10.18.
 */
public interface TransportApiService extends ScQueueHandler<ScProtoQueueMsg<TransportApiRequestMsg>, ScProtoQueueMsg<TransportApiResponseMsg>> {
}
