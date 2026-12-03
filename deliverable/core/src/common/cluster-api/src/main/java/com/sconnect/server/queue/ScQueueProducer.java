// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

import com.sconnect.server.common.msg.queue.TopicPartitionInfo;

public interface ScQueueProducer<T extends ScQueueMsg> {

    String getDefaultTopic();

    void send(TopicPartitionInfo tpi, T msg, ScQueueCallback callback);

    void stop();

}
