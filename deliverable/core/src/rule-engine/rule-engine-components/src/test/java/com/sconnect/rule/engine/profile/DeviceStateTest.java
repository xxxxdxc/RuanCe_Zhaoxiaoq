// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.profile;

import com.google.common.util.concurrent.Futures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.RuleEngineAlarmService;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.alarm.AlarmApiCallResult;
import com.sconnect.server.common.data.alarm.AlarmCreateOrUpdateActiveRequest;
import com.sconnect.server.common.data.alarm.AlarmInfo;
import com.sconnect.server.common.data.alarm.AlarmSeverity;
import com.sconnect.server.common.data.device.profile.AlarmCondition;
import com.sconnect.server.common.data.device.profile.AlarmConditionFilter;
import com.sconnect.server.common.data.device.profile.AlarmConditionFilterKey;
import com.sconnect.server.common.data.device.profile.AlarmConditionKeyType;
import com.sconnect.server.common.data.device.profile.AlarmRule;
import com.sconnect.server.common.data.device.profile.DeviceProfileAlarm;
import com.sconnect.server.common.data.device.profile.DeviceProfileData;
import com.sconnect.server.common.data.device.profile.SimpleAlarmConditionSpec;
import com.sconnect.server.common.data.id.AlarmId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.query.BooleanFilterPredicate;
import com.sconnect.server.common.data.query.EntityKeyValueType;
import com.sconnect.server.common.data.query.FilterPredicateValue;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.device.DeviceService;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class DeviceStateTest {

    private ScContext ctx;

    @BeforeEach
    public void beforeEach() {
        ctx = mock(ScContext.class);

        when(ctx.getDeviceService()).thenReturn(mock(DeviceService.class));

        AttributesService attributesService = mock(AttributesService.class);
        when(attributesService.find(any(), any(), any(AttributeScope.class), anyCollection())).thenReturn(Futures.immediateFuture(Collections.emptyList()));
        when(ctx.getAttributesService()).thenReturn(attributesService);

        RuleEngineAlarmService alarmService = mock(RuleEngineAlarmService.class);
        when(alarmService.findLatestActiveByOriginatorAndType(any(), any(), any())).thenReturn(null);
        when(alarmService.createAlarm(any())).thenAnswer(invocationOnMock -> {
            AlarmCreateOrUpdateActiveRequest request = invocationOnMock.getArgument(0);
            return AlarmApiCallResult.builder()
                    .successful(true)
                    .created(true)
                    .modified(true)
                    .alarm(new AlarmInfo(new Alarm(new AlarmId(UUID.randomUUID()))))
                    .build();
        });
        when(ctx.getAlarmService()).thenReturn(alarmService);

        when(ctx.newMsg(any(), any(ScMsgType.class), any(), any(), any(), any())).thenAnswer(invocationOnMock -> {
            ScMsgType type = invocationOnMock.getArgument(1);
            String data = invocationOnMock.getArgument(invocationOnMock.getArguments().length - 1);
            return ScMsg.newMsg()
                    .type(type)
                    .copyMetaData(ScMsgMetaData.EMPTY)
                    .data(data)
                    .build();
        });

    }

    @Test
    public void whenAttributeIsDeleted_thenUnneededAlarmRulesAreNotReevaluated() throws Exception {

        DeviceProfileAlarm alarmConfig = createAlarmConfigWithBoolAttrCondition("enabled", false);
        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        DeviceState deviceState = createDeviceState(deviceId, alarmConfig);

        ScMsg attributeUpdateMsg = ScMsg.newMsg()
                .type(ScMsgType.POST_ATTRIBUTES_REQUEST)
                .originator(deviceId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data("{ \"enabled\": false }")
                .build();

        deviceState.process(ctx, attributeUpdateMsg);

        ArgumentCaptor<ScMsg> resultMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx).enqueueForTellNext(resultMsgCaptor.capture(), eq("Alarm Created"));
        Alarm alarm = JacksonUtil.fromString(resultMsgCaptor.getValue().getData(), Alarm.class);

        deviceState.process(ctx, ScMsg.newMsg()
                .type(ScMsgType.ALARM_CLEAR)
                .originator(deviceId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(JacksonUtil.toString(alarm))
                .build());
        reset(ctx);

        String deletedAttributes = "{ \"attributes\": [ \"other\" ] }";
        deviceState.process(ctx, ScMsg.newMsg()
                .type(ScMsgType.ATTRIBUTES_DELETED)
                .originator(deviceId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(deletedAttributes)
                .build());
        verify(ctx, never()).enqueueForTellNext(any(), anyString());
    }

    @Test
    public void whenDeletingClearedAlarm_thenNoError() throws Exception {
        DeviceProfileAlarm alarmConfig = createAlarmConfigWithBoolAttrCondition("enabled", false);
        DeviceId deviceId = new DeviceId(UUID.randomUUID());
        DeviceState deviceState = createDeviceState(deviceId, alarmConfig);

        ScMsg attributeUpdateMsg = ScMsg.newMsg()
                .type(ScMsgType.POST_ATTRIBUTES_REQUEST)
                .originator(deviceId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data("{ \"enabled\": false }")
                .build();

        deviceState.process(ctx, attributeUpdateMsg);
        ArgumentCaptor<ScMsg> resultMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        verify(ctx).enqueueForTellNext(resultMsgCaptor.capture(), eq("Alarm Created"));
        Alarm alarm = JacksonUtil.fromString(resultMsgCaptor.getValue().getData(), Alarm.class);

        deviceState.process(ctx, ScMsg.newMsg()
                .type(ScMsgType.ALARM_CLEAR)
                .originator(deviceId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(JacksonUtil.toString(alarm))
                .build());

        ScMsg alarmDeleteNotification = ScMsg.newMsg()
                .type(ScMsgType.ALARM_DELETE)
                .originator(deviceId)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(JacksonUtil.toString(alarm))
                .build();
        assertDoesNotThrow(() -> {
            deviceState.process(ctx, alarmDeleteNotification);
        });
    }


    private DeviceState createDeviceState(DeviceId deviceId, DeviceProfileAlarm... alarmConfigs) {
        DeviceProfile deviceProfile = new DeviceProfile();
        DeviceProfileData profileData = new DeviceProfileData();
        profileData.setAlarms(List.of(alarmConfigs));
        deviceProfile.setProfileData(profileData);

        ProfileState profileState = new ProfileState(deviceProfile);
        return new DeviceState(ctx, new ScDeviceProfileNodeConfiguration(),
                deviceId, profileState, null);
    }

    private DeviceProfileAlarm createAlarmConfigWithBoolAttrCondition(String key, boolean value) {

        AlarmConditionFilter condition = new AlarmConditionFilter();
        condition.setKey(new AlarmConditionFilterKey(AlarmConditionKeyType.ATTRIBUTE, key));
        condition.setValueType(EntityKeyValueType.BOOLEAN);
        BooleanFilterPredicate predicate = new BooleanFilterPredicate();
        predicate.setOperation(BooleanFilterPredicate.BooleanOperation.EQUAL);
        predicate.setValue(new FilterPredicateValue<>(value));
        condition.setPredicate(predicate);

        DeviceProfileAlarm alarmConfig = new DeviceProfileAlarm();
        alarmConfig.setId("MyAlarmID");
        alarmConfig.setAlarmType("MyAlarm");
        AlarmRule alarmRule = new AlarmRule();
        AlarmCondition alarmCondition = new AlarmCondition();
        alarmCondition.setSpec(new SimpleAlarmConditionSpec());
        alarmCondition.setCondition(List.of(condition));
        alarmRule.setCondition(alarmCondition);
        alarmConfig.setCreateRules(new TreeMap<>(Map.of(AlarmSeverity.CRITICAL, alarmRule)));

        return alarmConfig;
    }

}
