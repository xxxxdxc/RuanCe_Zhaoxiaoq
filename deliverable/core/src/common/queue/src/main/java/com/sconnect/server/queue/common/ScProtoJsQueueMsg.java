// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.common;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.util.JsonFormat;
import com.sconnect.server.queue.ScQueueMsgHeaders;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class ScProtoJsQueueMsg<T extends com.google.protobuf.GeneratedMessageV3> extends ScProtoQueueMsg<T> {

    public ScProtoJsQueueMsg(UUID key, T value) {
        super(key, value);
    }

    public ScProtoJsQueueMsg(UUID key, T value, ScQueueMsgHeaders headers) {
        super(key, value, headers);
    }

    @Override
    public byte[] getData() {
        try {
            return JsonFormat.printer().print(value).getBytes(StandardCharsets.UTF_8);
        } catch (InvalidProtocolBufferException e) {
            throw new RuntimeException(e);
        }
    }
}
