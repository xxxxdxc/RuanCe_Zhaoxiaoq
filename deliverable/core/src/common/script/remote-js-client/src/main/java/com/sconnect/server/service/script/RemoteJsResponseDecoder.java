// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.script;

import com.google.protobuf.util.JsonFormat;
import com.sconnect.server.gen.js.JsInvokeProtos;
import com.sconnect.server.queue.ScQueueMsg;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.kafka.ScKafkaDecoder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Created by ashvayka on 25.09.18.
 */
public class RemoteJsResponseDecoder implements ScKafkaDecoder<ScProtoQueueMsg<JsInvokeProtos.RemoteJsResponse>> {

    @Override
    public ScProtoQueueMsg<JsInvokeProtos.RemoteJsResponse> decode(ScQueueMsg msg) throws IOException {
        JsInvokeProtos.RemoteJsResponse.Builder builder = JsInvokeProtos.RemoteJsResponse.newBuilder();
        JsonFormat.parser().ignoringUnknownFields().merge(new String(msg.getData(), StandardCharsets.UTF_8), builder);
        return new ScProtoQueueMsg<>(msg.getKey(), builder.build(), msg.getHeaders());
    }
}
