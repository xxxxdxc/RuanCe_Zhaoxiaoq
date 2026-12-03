// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static com.sconnect.server.common.data.msg.ScMsgType.ATTRIBUTES_UPDATED;
import static com.sconnect.server.common.data.msg.ScMsgType.POST_ATTRIBUTES_REQUEST;

class ScMsgTypeFilterNodeTest {

    private DeviceId deviceId;
    private ScContext ctx;
    private ScMsgTypeFilterNode node;

    @BeforeEach
    void setUp() throws ScNodeException {
        ctx = mock(ScContext.class);
        var config = new ScMsgTypeFilterNodeConfiguration().defaultConfiguration();
        deviceId = new DeviceId(UUID.randomUUID());
        node = new ScMsgTypeFilterNode();
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
    }

    @AfterEach
    void tearDown() {
        node.destroy();
    }

    @Test
    void givenPostAttributes_whenOnMsg_then_True() {
        // GIVEN
        ScMsg msg = getScMsg(deviceId, POST_ATTRIBUTES_REQUEST);

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.TRUE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    @Test
    void givenAttributesUpdated_whenOnMsg_then_False() {
        // GIVEN
        ScMsg msg = getScMsg(deviceId, ATTRIBUTES_UPDATED);

        // WHEN
        node.onMsg(ctx, msg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.FALSE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(msg);
    }

    private ScMsg getScMsg(EntityId entityId, ScMsgType msgType) {
        return ScMsg.newMsg()
                .type(msgType)
                .originator(entityId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
    }

}
