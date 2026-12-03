// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.common;

import lombok.Data;
import com.sconnect.server.queue.ScQueueMsg;
import com.sconnect.server.queue.ScQueueMsgHeaders;

import java.util.UUID;

@Data
public class ScProtoQueueMsg<T extends com.google.protobuf.GeneratedMessageV3> implements ScQueueMsg {

    private final UUID key;
    protected final T value;
    private final ScQueueMsgHeaders headers;

    public ScProtoQueueMsg(UUID key, T value) {
        this(key, value, new DefaultScQueueMsgHeaders());
    }

    public ScProtoQueueMsg(UUID key, T value, ScQueueMsgHeaders headers) {
        this.key = key;
        this.value = value;
        this.headers = headers;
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
        return value != null ? value.toByteArray() : null;
    }

}
