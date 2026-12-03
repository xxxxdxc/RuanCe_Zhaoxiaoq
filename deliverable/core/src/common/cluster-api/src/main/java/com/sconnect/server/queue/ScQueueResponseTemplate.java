// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

import com.sconnect.server.common.msg.queue.TopicPartitionInfo;

import java.util.Set;

public interface ScQueueResponseTemplate<Request extends ScQueueMsg, Response extends ScQueueMsg> {

    void subscribe();

    void subscribe(Set<TopicPartitionInfo> partitions);

    void launch(ScQueueHandler<Request, Response> handler);

    void stop();
}
