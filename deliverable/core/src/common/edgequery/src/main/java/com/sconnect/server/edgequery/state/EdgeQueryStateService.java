// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.state;

import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.EdgeQueryEventType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.PartitionedQueueConsumerManager;

import java.util.List;
import java.util.Set;

public interface EdgeQueryStateService {

    void init(PartitionedQueueConsumerManager<ScProtoQueueMsg<ToEdgeQueryMsg>> eventConsumer, List<PartitionedQueueConsumerManager<?>> otherConsumers);

    void process(Set<TopicPartitionInfo> partitions);

    void save(TenantId tenantId, ObjectType type, String key, EdgeQueryEventType eventType, ToEdgeQueryMsg msg);

    boolean isReady();

    void stop();

}
