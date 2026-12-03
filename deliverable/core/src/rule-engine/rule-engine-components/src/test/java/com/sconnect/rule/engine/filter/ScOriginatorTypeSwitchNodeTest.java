// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class ScOriginatorTypeSwitchNodeTest {

    private static final UUID RANDOM_UUID = UUID.randomUUID();

    private ScOriginatorTypeSwitchNode node;

    private ScContext ctx;

    @BeforeEach
    void setUp() {
        ctx = mock(ScContext.class);
        node = new ScOriginatorTypeSwitchNode();
    }

    @AfterEach
    void tearDown() {
        node.destroy();
    }

    @Test
    void givenAllTypes_whenOnMsg_then_allTypesSupported() throws ScNodeException {
        // GIVEN
        List<ScMsg> scMsgList = new ArrayList<>();
        var entityTypes = EntityType.values();
        for (var entityType : entityTypes) {
            var entityId = EntityIdFactory.getByTypeAndUuid(entityType, RANDOM_UUID);
            scMsgList.add(getScMsg(entityId));
        }

        // WHEN
        for (ScMsg scMsg : scMsgList) {
            node.onMsg(ctx, scMsg);
        }

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        ArgumentCaptor<String> nodeConnectionCapture = ArgumentCaptor.forClass(String.class);
        verify(ctx, times(scMsgList.size())).tellNext(newMsgCaptor.capture(), nodeConnectionCapture.capture());
        verify(ctx, never()).tellFailure(any(), any());
        var resultMsgs = newMsgCaptor.getAllValues();
        var resultNodeConnections = nodeConnectionCapture.getAllValues();
        for (int i = 0; i < resultMsgs.size(); i++) {
            var msg = resultMsgs.get(i);
            assertThat(msg).isNotNull();
            assertThat(msg).isSameAs(scMsgList.get(i));
            assertThat(resultNodeConnections.get(i))
                    .isEqualTo(msg.getOriginator().getEntityType().getNormalName());
        }
    }

    private ScMsg getScMsg(EntityId entityId) {
        return ScMsg.newMsg()
                .type(ScMsgType.POST_ATTRIBUTES_REQUEST)
                .originator(entityId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
    }

}
