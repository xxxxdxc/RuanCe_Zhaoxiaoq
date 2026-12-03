// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.service;

import com.sconnect.server.gen.transport.TransportProtos.TransportApiResponseMsg;
import com.sconnect.server.queue.ScQueueMsg;
import com.sconnect.server.queue.kafka.ScKafkaDecoder;

import java.io.IOException;

public class TransportApiResponseDecoder implements ScKafkaDecoder<TransportApiResponseMsg> {

    @Override
    public TransportApiResponseMsg decode(ScQueueMsg msg) throws IOException {
        return TransportApiResponseMsg.parseFrom(msg.getData());
    }
}
