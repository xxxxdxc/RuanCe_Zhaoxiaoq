// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.common;

import lombok.Data;
import com.sconnect.server.queue.ScQueueMsg;

import java.util.UUID;

@Data
public class DefaultScQueueMsg implements ScQueueMsg {
    private final UUID key;
    private final byte[] data;
    private final DefaultScQueueMsgHeaders headers;

    public DefaultScQueueMsg(ScQueueMsg msg) {
        this.key = msg.getKey();
        this.data = msg.getData();
        DefaultScQueueMsgHeaders headers = new DefaultScQueueMsgHeaders();
        msg.getHeaders().getData().forEach(headers::put);
        this.headers = headers;
    }

}
