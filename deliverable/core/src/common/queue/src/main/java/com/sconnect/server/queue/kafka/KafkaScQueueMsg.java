// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.kafka;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import com.sconnect.server.queue.ScQueueMsg;
import com.sconnect.server.queue.ScQueueMsgHeaders;
import com.sconnect.server.queue.common.DefaultScQueueMsgHeaders;

import java.util.UUID;

public class KafkaScQueueMsg implements ScQueueMsg {

    private static final int UUID_LENGTH = 36;

    private final UUID key;
    private final ScQueueMsgHeaders headers;
    private final byte[] data;

    public KafkaScQueueMsg(ConsumerRecord<String, byte[]> record) {
        if (record.key().length() <= UUID_LENGTH) {
            this.key = UUID.fromString(record.key());
        } else {
            this.key = UUID.randomUUID();
        }
        ScQueueMsgHeaders headers = new DefaultScQueueMsgHeaders();
        record.headers().forEach(header -> {
            headers.put(header.key(), header.value());
        });
        this.headers = headers;
        this.data = record.value();
    }

    @Override
    public UUID getKey() {
        return key;
    }

    @Override
    public ScQueueMsgHeaders getHeaders() {
        return headers;
    }

    @Override
    public byte[] getData() {
        return data;
    }
}
