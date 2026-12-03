// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf;

import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.exception.CalculatedFieldStateException;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.PartitionedQueueConsumerManager;
import com.sconnect.server.queue.discovery.QueueKey;
import com.sconnect.server.service.cf.ctx.CalculatedFieldEntityCtxId;
import com.sconnect.server.service.cf.ctx.state.CalculatedFieldState;

import java.util.Set;

public interface CalculatedFieldStateService {

    void init(PartitionedQueueConsumerManager<ScProtoQueueMsg<ToCalculatedFieldMsg>> eventConsumer);

    void persistState(CalculatedFieldEntityCtxId stateId, CalculatedFieldState state, ScCallback callback) throws CalculatedFieldStateException;

    void deleteState(CalculatedFieldEntityCtxId stateId, ScCallback callback);

    void restore(QueueKey queueKey, Set<TopicPartitionInfo> partitions);

    void delete(Set<TopicPartitionInfo> partitions);

    Set<TopicPartitionInfo> getPartitions();

    void stop();

}
