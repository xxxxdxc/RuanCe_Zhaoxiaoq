// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.delay;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.RuleNodeId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.msg.ScMsgProcessingCtx;
import com.sconnect.server.common.msg.queue.ScMsgCallback;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class ScMsgDelayNodeTest {

    final DeviceId deviceId = new DeviceId(UUID.fromString("5770153d-6ca2-4447-8a54-5d8a4538e052"));
    final RuleNodeId ruleNodeId = new RuleNodeId(UUID.fromString("ee682a85-7f5a-4182-91bc-46e555138fe2"));

    ScMsgDelayNode node;

    @Mock
    ScContext ctxMock;

    @BeforeEach
    void setUp() throws ScNodeException {
        node = new ScMsgDelayNode();
        var config = new ScMsgDelayNodeConfiguration().defaultConfiguration();
        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        lenient().when(ctxMock.getSelfId()).thenReturn(ruleNodeId);
    }

    @Test
    void shouldPreserveRuleNodeCounterAndResetCallbackWhenEnqueuingDelayedMsg() {
        // GIVEN
        int ruleNodeExecCounter = 5;
        var originalMsg = ScMsg.newMsg()
                .id(UUID.randomUUID())
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(deviceId)
                .metaData(ScMsgMetaData.EMPTY)
                .data("{\"temperature\":42}")
                .ctx(new ScMsgProcessingCtx(ruleNodeExecCounter))
                .build();

        String originalMsgId = originalMsg.getId().toString();
        var tickMsg = ScMsg.newMsg()
                .type(ScMsgType.DELAY_TIMEOUT_SELF_MSG)
                .originator(ruleNodeId)
                .metaData(ScMsgMetaData.EMPTY)
                .data(originalMsgId)
                .build();
        given(ctxMock.newMsg(null, ScMsgType.DELAY_TIMEOUT_SELF_MSG, ruleNodeId, null, ScMsgMetaData.EMPTY, originalMsgId)).willReturn(tickMsg);

        node.onMsg(ctxMock, originalMsg);

        // WHEN
        node.onMsg(ctxMock, tickMsg);

        // THEN
        var msgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        then(ctxMock).should().enqueueForTellNext(msgCaptor.capture(), eq(ScNodeConnectionType.SUCCESS));

        var enqueuedMsg = msgCaptor.getValue();
        assertThat(enqueuedMsg).usingRecursiveComparison()
                .ignoringFields("id", "ts", "callback")
                .isEqualTo(originalMsg);

        assertThat(enqueuedMsg.getId()).isNotNull().isNotEqualTo(originalMsg.getId());
        assertThat(enqueuedMsg.getAndIncrementRuleNodeCounter()).isEqualTo(ruleNodeExecCounter);
        assertThat(enqueuedMsg.getCallback()).isSameAs(ScMsgCallback.EMPTY);
    }

}
