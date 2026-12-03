// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.edgequery;

import com.sconnect.server.gen.transport.TransportProtos.FromEdgeQueryMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueHandler;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.PartitionedQueueResponseTemplate;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

public interface EdgeQueryQueueFactory {

    ScQueueConsumer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryEventsConsumer();

    ScQueueConsumer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryEventsToBackupConsumer();

    ScQueueConsumer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryStateConsumer();

    ScQueueProducer<ScProtoQueueMsg<ToEdgeQueryMsg>> createEdgeQueryStateProducer();

    PartitionedQueueResponseTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> createEdgeQueryResponseTemplate(ScQueueHandler<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> handler);

    ScQueueAdmin getEdgeQueryQueueAdmin();

}
