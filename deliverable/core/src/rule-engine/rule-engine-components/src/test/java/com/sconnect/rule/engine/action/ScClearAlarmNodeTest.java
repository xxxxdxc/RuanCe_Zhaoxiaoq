// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.action;

import com.datastax.oss.driver.api.core.uuid.Uuids;
import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.FluentFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.ListeningExecutor;
import com.sconnect.common.util.DirectListeningExecutor;
import com.sconnect.rule.engine.api.RuleEngineAlarmService;
import com.sconnect.rule.engine.api.ScriptEngine;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.alarm.AlarmApiCallResult;
import com.sconnect.server.common.data.alarm.AlarmInfo;
import com.sconnect.server.common.data.alarm.AlarmSeverity;
import com.sconnect.server.common.data.id.AlarmId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.script.ScriptLanguage;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.function.Consumer;

import static com.google.common.util.concurrent.Futures.immediateFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScClearAlarmNodeTest {

    @Mock
    ScContext ctxMock;
    @Mock
    RuleEngineAlarmService alarmServiceMock;
    @Mock
    ScriptEngine alarmDetailsScriptMock;

    @Captor
    ArgumentCaptor<Runnable> successCaptor;
    @Captor
    ArgumentCaptor<Consumer<Throwable>> failureCaptor;

    ScClearAlarmNode node;

    final TenantId tenantId = TenantId.fromUUID(Uuids.timeBased());
    final EntityId msgOriginator = new DeviceId(Uuids.timeBased());
    final EntityId alarmOriginator = new AlarmId(Uuids.timeBased());
    ScMsgMetaData metadata;

    ListeningExecutor dbExecutor;

    @BeforeEach
    void before() {
        dbExecutor = DirectListeningExecutor.INSTANCE;
        metadata = new ScMsgMetaData();
    }

    @Test
    void alarmCanBeCleared() {
        initWithClearAlarmScript();
        metadata.putValue("key", "value");
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(msgOriginator)
                .copyMetaData(metadata)
                .data("{\"temperature\": 50}")
                .build();

        long oldEndDate = System.currentTimeMillis();
        Alarm activeAlarm = Alarm.builder().type("SomeType").tenantId(tenantId).originator(msgOriginator).severity(AlarmSeverity.WARNING).endTs(oldEndDate).build();

        Alarm expectedAlarm = Alarm.builder()
                .tenantId(tenantId)
                .originator(msgOriginator)
                .cleared(true)
                .severity(AlarmSeverity.WARNING)
                .propagate(false)
                .type("SomeType")
                .details(null)
                .endTs(oldEndDate)
                .build();

        when(alarmDetailsScriptMock.executeJsonAsync(msg)).thenReturn(immediateFuture(null));
        when(alarmServiceMock.findLatestActiveByOriginatorAndTypeAsync(tenantId, msgOriginator, "SomeType")).thenReturn(FluentFuture.from(immediateFuture(activeAlarm)));
        when(alarmServiceMock.clearAlarm(eq(activeAlarm.getTenantId()), eq(activeAlarm.getOriginator()), eq(activeAlarm.getId()), anyLong(), nullable(JsonNode.class)))
                .thenReturn(AlarmApiCallResult.builder()
                        .successful(true)
                        .cleared(true)
                        .alarm(new AlarmInfo(expectedAlarm))
                        .build());

        node.onMsg(ctxMock, msg);

        verify(ctxMock).enqueue(any(), successCaptor.capture(), failureCaptor.capture());
        successCaptor.getValue().run();
        verify(ctxMock).tellNext(any(), eq("Cleared"));

        ArgumentCaptor<ScMsg> msgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        ArgumentCaptor<ScMsgType> typeCaptor = ArgumentCaptor.forClass(ScMsgType.class);
        ArgumentCaptor<EntityId> originatorCaptor = ArgumentCaptor.forClass(EntityId.class);
        ArgumentCaptor<ScMsgMetaData> metadataCaptor = ArgumentCaptor.forClass(ScMsgMetaData.class);
        ArgumentCaptor<String> dataCaptor = ArgumentCaptor.forClass(String.class);
        verify(ctxMock).transformMsg(msgCaptor.capture(), typeCaptor.capture(), originatorCaptor.capture(), metadataCaptor.capture(), dataCaptor.capture());

        assertThat(ScMsgType.ALARM).isEqualTo(typeCaptor.getValue());
        assertThat(msgOriginator).isEqualTo(originatorCaptor.getValue());
        assertThat("value").isEqualTo(metadataCaptor.getValue().getValue("key"));
        assertThat(Boolean.TRUE.toString()).isEqualTo(metadataCaptor.getValue().getValue(DataConstants.IS_CLEARED_ALARM));
        assertThat(metadata).isNotSameAs(metadataCaptor.getValue());

        Alarm actualAlarm = JacksonUtil.fromBytes(dataCaptor.getValue().getBytes(), Alarm.class);
        assertThat(actualAlarm).isEqualTo(expectedAlarm);
    }

    @Test
    void alarmCanBeClearedWithAlarmOriginator() {
        initWithClearAlarmScript();
        metadata.putValue("key", "value");
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(alarmOriginator)
                .copyMetaData(metadata)
                .data("{\"temperature\": 50}")
                .build();

        long oldEndDate = System.currentTimeMillis();
        AlarmId id = new AlarmId(alarmOriginator.getId());
        Alarm activeAlarm = Alarm.builder().type("SomeType").tenantId(tenantId).originator(msgOriginator).severity(AlarmSeverity.WARNING).endTs(oldEndDate).build();
        activeAlarm.setId(id);

        Alarm expectedAlarm = Alarm.builder()
                .tenantId(tenantId)
                .originator(msgOriginator)
                .cleared(true)
                .severity(AlarmSeverity.WARNING)
                .propagate(false)
                .type("SomeType")
                .details(null)
                .endTs(oldEndDate)
                .build();
        expectedAlarm.setId(id);

        when(alarmDetailsScriptMock.executeJsonAsync(msg)).thenReturn(immediateFuture(null));
        when(alarmServiceMock.findAlarmByIdAsync(tenantId, id)).thenReturn(immediateFuture(activeAlarm));
        when(alarmServiceMock.clearAlarm(eq(activeAlarm.getTenantId()), eq(activeAlarm.getOriginator()), eq(activeAlarm.getId()), anyLong(), nullable(JsonNode.class)))
                .thenReturn(AlarmApiCallResult.builder()
                        .successful(true)
                        .cleared(true)
                        .alarm(new AlarmInfo(expectedAlarm))
                        .build());

        node.onMsg(ctxMock, msg);

        verify(ctxMock).enqueue(any(), successCaptor.capture(), failureCaptor.capture());
        successCaptor.getValue().run();
        verify(ctxMock).tellNext(any(), eq("Cleared"));

        ArgumentCaptor<ScMsg> msgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        ArgumentCaptor<ScMsgType> typeCaptor = ArgumentCaptor.forClass(ScMsgType.class);
        ArgumentCaptor<EntityId> originatorCaptor = ArgumentCaptor.forClass(EntityId.class);
        ArgumentCaptor<ScMsgMetaData> metadataCaptor = ArgumentCaptor.forClass(ScMsgMetaData.class);
        ArgumentCaptor<String> dataCaptor = ArgumentCaptor.forClass(String.class);
        verify(ctxMock).transformMsg(msgCaptor.capture(), typeCaptor.capture(), originatorCaptor.capture(), metadataCaptor.capture(), dataCaptor.capture());

        assertThat(ScMsgType.ALARM).isEqualTo(typeCaptor.getValue());
        assertThat(alarmOriginator).isEqualTo(originatorCaptor.getValue());
        assertThat("value").isEqualTo(metadataCaptor.getValue().getValue("key"));
        assertThat(Boolean.TRUE.toString()).isEqualTo(metadataCaptor.getValue().getValue(DataConstants.IS_CLEARED_ALARM));
        assertThat(metadata).isNotSameAs(metadataCaptor.getValue());

        Alarm actualAlarm = JacksonUtil.fromBytes(dataCaptor.getValue().getBytes(), Alarm.class);
        assertThat(actualAlarm).isEqualTo(expectedAlarm);
    }

    private void initWithClearAlarmScript() {
        try {
            ScClearAlarmNodeConfiguration config = new ScClearAlarmNodeConfiguration();
            config.setAlarmType("SomeType");
            config.setScriptLang(ScriptLanguage.JS);
            config.setAlarmDetailsBuildJs("DETAILS");
            ScNodeConfiguration nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

            when(ctxMock.createScriptEngine(ScriptLanguage.JS, "DETAILS")).thenReturn(alarmDetailsScriptMock);

            when(ctxMock.getTenantId()).thenReturn(tenantId);
            when(ctxMock.getAlarmService()).thenReturn(alarmServiceMock);
            when(ctxMock.getDbCallbackExecutor()).thenReturn(dbExecutor);

            node = new ScClearAlarmNode();
            node.init(ctxMock, nodeConfiguration);
        } catch (ScNodeException ex) {
            throw new IllegalStateException(ex);
        }
    }

}
