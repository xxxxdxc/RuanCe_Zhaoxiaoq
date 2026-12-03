// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.msg;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.jeasy.random.EasyRandom;
import org.jeasy.random.EasyRandomParameters;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.gen.MsgProtos.ScMsgProto;
import com.sconnect.server.common.msg.queue.ScMsgCallback;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class ScMsgSerDesTest {

    private static final ObjectMapper objectMapper = new ObjectMapper();

    static EasyRandom easyRandom;

    @BeforeAll
    static void init() {
        EasyRandomParameters parameters = new EasyRandomParameters()
                .randomize(ScMsgCallback.class, () -> ScMsgCallback.EMPTY)
                .randomize(EntityId.class, () -> new DeviceId(UUID.randomUUID()));
        easyRandom = new EasyRandom(parameters);
    }

    @Test
    public void scMsgProtoSerializationDeserialization() {
        ScMsgMetaData metaData = new ScMsgMetaData(Map.of("key1", "value1", "key2", "value2"));
        DeviceId deviceId = new DeviceId(UUID.randomUUID());

        ScMsg original = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(deviceId)
                .metaData(metaData)
                .data("{\"temperature\":42}")
                .build();

        ScMsgProto proto = ScMsg.toProto(original);
        ScMsg restored = ScMsg.fromProto(null, proto, ScMsgCallback.EMPTY);

        assertNotNull(restored);
        assertEquals(original.getId(), restored.getId());
        assertEquals(original.getType(), restored.getType());
        assertEquals(original.getData(), restored.getData());
        assertEquals(original.getOriginator(), restored.getOriginator());
        assertEquals(original.getMetaData().getData(), restored.getMetaData().getData());
    }

    @Test
    public void scMsgJsonSerializationDeserialization() throws Exception {
        ScMsg scMsg = easyRandom.nextObject(ScMsg.class);
        byte[] bytes = objectMapper.writeValueAsBytes(scMsg);
        ScMsg deserializedScMsg = objectMapper.readValue(bytes, ScMsg.class);
        assertNotNull(deserializedScMsg);

        assertEquals(scMsg.getQueueName(), deserializedScMsg.getQueueName());
        assertEquals(scMsg.getId(), deserializedScMsg.getId());
        assertEquals(scMsg.getTs(), deserializedScMsg.getTs());
        assertEquals(scMsg.getType(), deserializedScMsg.getType());
        assertEquals(scMsg.getInternalType(), deserializedScMsg.getInternalType());
        assertEquals(scMsg.getOriginator(), deserializedScMsg.getOriginator());
        assertEquals(scMsg.getCustomerId(), deserializedScMsg.getCustomerId());
        assertEquals(scMsg.getMetaData(), deserializedScMsg.getMetaData());
        assertEquals(scMsg.getDataType(), deserializedScMsg.getDataType());
        assertEquals(scMsg.getData(), deserializedScMsg.getData());
        assertEquals(scMsg.getRuleChainId(), deserializedScMsg.getRuleChainId());
        assertEquals(scMsg.getRuleNodeId(), deserializedScMsg.getRuleNodeId());
        assertEquals(scMsg.getCorrelationId(), deserializedScMsg.getCorrelationId());
        assertEquals(scMsg.getPartition(), deserializedScMsg.getPartition());
    }

}
