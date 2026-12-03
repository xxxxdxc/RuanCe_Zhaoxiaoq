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
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class ScCheckMessageNodeTest {

    private static final DeviceId DEVICE_ID = new DeviceId(UUID.randomUUID());
    private static final ScMsg EMPTY_POST_ATTRIBUTES_MSG = ScMsg.newMsg()
            .type(ScMsgType.POST_ATTRIBUTES_REQUEST)
            .originator(DEVICE_ID)
            .copyMetaData(ScMsgMetaData.EMPTY)
            .data(ScMsg.EMPTY_JSON_OBJECT)
            .build();

    private ScCheckMessageNode node;

    private ScContext ctx;

    @BeforeEach
    void setUp() {
        ctx = mock(ScContext.class);
        node = new ScCheckMessageNode();
    }

    @AfterEach
    void tearDown() {
        node.destroy();
    }

    @Test
    void givenDefaultConfig_whenOnMsg_then_True() throws ScNodeException {
        // GIVEN
        var configuration = new ScCheckMessageNodeConfiguration().defaultConfiguration();
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(configuration)));

        // WHEN
        node.onMsg(ctx, EMPTY_POST_ATTRIBUTES_MSG);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.TRUE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(EMPTY_POST_ATTRIBUTES_MSG);
    }

    @Test
    void givenCustomConfigWithoutCheckAllKeysAndWithEmptyLists_whenOnMsg_then_False() throws ScNodeException {
        // GIVEN
        var configuration = new ScCheckMessageNodeConfiguration().defaultConfiguration();
        configuration.setCheckAllKeys(false);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(configuration)));

        // WHEN
        node.onMsg(ctx, EMPTY_POST_ATTRIBUTES_MSG);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.FALSE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(EMPTY_POST_ATTRIBUTES_MSG);
    }

    @Test
    void givenCustomConfigWithCheckAllKeys_whenOnMsg_then_True() throws ScNodeException {
        // GIVEN
        var configuration = new ScCheckMessageNodeConfiguration().defaultConfiguration();
        configuration.setMessageNames(List.of("temperature-0"));
        configuration.setMetadataNames(List.of("deviceName", "deviceType", "ts"));
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(configuration)));

        ScMsg scMsg = getScMsg();

        // WHEN
        node.onMsg(ctx, scMsg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.TRUE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(scMsg);
    }

    @Test
    void givenCustomConfigWithCheckAllKeys_whenOnMsg_then_False() throws ScNodeException {
        // GIVEN
        var configuration = new ScCheckMessageNodeConfiguration().defaultConfiguration();
        configuration.setMessageNames(List.of("temperature-0", "temperature-1"));
        configuration.setMetadataNames(List.of("deviceName", "deviceType", "ts"));
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(configuration)));

        ScMsg scMsg = getScMsg();

        // WHEN
        node.onMsg(ctx, scMsg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.FALSE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(scMsg);
    }

    @Test
    void givenCustomConfigWithoutCheckAllKeys_whenOnMsg_then_True() throws ScNodeException {
        // GIVEN
        var configuration = new ScCheckMessageNodeConfiguration().defaultConfiguration();
        configuration.setMessageNames(List.of("temperature-0", "temperature-1"));
        configuration.setCheckAllKeys(false);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(configuration)));

        ScMsg scMsg = getScMsg();

        // WHEN
        node.onMsg(ctx, scMsg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.TRUE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(scMsg);
    }

    @Test
    void givenCustomConfigWithoutCheckAllKeysAndEmptyMsg_whenOnMsg_then_False() throws ScNodeException {
        // GIVEN
        var configuration = new ScCheckMessageNodeConfiguration().defaultConfiguration();
        configuration.setMessageNames(List.of("temperature-0", "temperature-1"));
        configuration.setCheckAllKeys(false);
        node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(configuration)));

        ScMsg scMsg = getScMsg(true);

        // WHEN
        node.onMsg(ctx, scMsg);

        // THEN
        ArgumentCaptor<ScMsg> newMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx, times(1)).tellNext(newMsgCaptor.capture(), eq(ScNodeConnectionType.FALSE));
        verify(ctx, never()).tellFailure(any(), any());
        ScMsg newMsg = newMsgCaptor.getValue();
        assertThat(newMsg).isNotNull();
        assertThat(newMsg).isSameAs(scMsg);
    }

    private ScMsg getScMsg() {
        return getScMsg(false);
    }

    private ScMsg getScMsg(boolean emptyData) {
        String data = emptyData ? ScMsg.EMPTY_JSON_OBJECT : "{\"temperature-0\": 25}";
        var metadata = new ScMsgMetaData();
        metadata.putValue(DataConstants.DEVICE_NAME, "Test Device");
        metadata.putValue(DataConstants.DEVICE_TYPE, DataConstants.DEFAULT_DEVICE_TYPE);
        metadata.putValue("ts", String.valueOf(System.currentTimeMillis()));
        return ScMsg.newMsg()
                .type(ScMsgType.POST_ATTRIBUTES_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(metadata)
                .data(data)
                .build();
    }

}
