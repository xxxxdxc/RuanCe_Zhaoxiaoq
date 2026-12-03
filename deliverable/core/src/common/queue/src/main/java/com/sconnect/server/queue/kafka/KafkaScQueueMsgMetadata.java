// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.kafka;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.apache.kafka.clients.producer.RecordMetadata;
import com.sconnect.server.queue.ScQueueMsgMetadata;

@Data
@AllArgsConstructor
public class KafkaScQueueMsgMetadata implements ScQueueMsgMetadata {
    private RecordMetadata metadata;
}
