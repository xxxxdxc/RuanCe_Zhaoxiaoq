// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

import com.sconnect.server.common.msg.queue.TopicPartitionInfo;

import java.util.List;
import java.util.Set;

public interface ScQueueConsumer<T extends ScQueueMsg> {

    String getTopic();

    void subscribe();

    void subscribe(Set<TopicPartitionInfo> partitions);

    void stop();

    void unsubscribe();

    List<T> poll(long durationInMillis);

    void commit();

    boolean isStopped();

    Set<TopicPartitionInfo> getPartitions();

    List<String> getFullTopicNames();

}
