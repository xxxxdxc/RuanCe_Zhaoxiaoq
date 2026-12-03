// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.common.state;

import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.queue.ScQueueMsg;
import com.sconnect.server.queue.common.consumer.PartitionedQueueConsumerManager;
import com.sconnect.server.queue.discovery.QueueKey;

import java.util.Collections;
import java.util.Set;

import static com.sconnect.server.common.msg.queue.TopicPartitionInfo.withTopic;

public class DefaultQueueStateService<E extends ScQueueMsg, S extends ScQueueMsg> extends QueueStateService<E, S> {

    public DefaultQueueStateService(PartitionedQueueConsumerManager<E> eventConsumer) {
        super(eventConsumer, Collections.emptyList());
    }

    @Override
    protected void addPartitions(QueueKey queueKey, Set<TopicPartitionInfo> partitions, RestoreCallback callback) {
        if (callback != null) {
            for (TopicPartitionInfo partition : partitions) {
                callback.onPartitionRestored(partition);
            }
            callback.onAllPartitionsRestored();
        }
        eventConsumer.addPartitions(partitions);
        for (PartitionedQueueConsumerManager<?> consumer : otherConsumers) {
            consumer.addPartitions(withTopic(partitions, consumer.getTopic()));
        }
    }

}
