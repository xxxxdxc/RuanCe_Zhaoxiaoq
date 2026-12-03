// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf;

import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.action.ScAlarmResult;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.List;

@Data
@Builder
@RequiredArgsConstructor
public class AlarmCalculatedFieldResult implements CalculatedFieldResult {

    private final ScAlarmResult alarmResult;

    @Override
    public ScMsg toScMsg(EntityId entityId, String cfName, List<CalculatedFieldId> cfIds) {
        ScMsgType msgType;
        ScMsgMetaData metaData = new ScMsgMetaData();
        if (alarmResult.isCreated()) {
            msgType = ScMsgType.ALARM_CREATED;
            metaData.putValue(DataConstants.IS_NEW_ALARM, Boolean.TRUE.toString());
        } else if (alarmResult.isUpdated()) {
            msgType = ScMsgType.ALARM_UPDATED;
            metaData.putValue(DataConstants.IS_EXISTING_ALARM, Boolean.TRUE.toString());
        } else if (alarmResult.isSeverityUpdated()) {
            msgType = ScMsgType.ALARM_SEVERITY_UPDATED;
            metaData.putValue(DataConstants.IS_EXISTING_ALARM, Boolean.TRUE.toString());
            metaData.putValue(DataConstants.IS_SEVERITY_UPDATED_ALARM, Boolean.TRUE.toString());
        } else {
            msgType = ScMsgType.ALARM_CLEAR;
            metaData.putValue(DataConstants.IS_CLEARED_ALARM, Boolean.TRUE.toString());
        }
        if (alarmResult.getConditionRepeats() != null) {
            metaData.putValue(DataConstants.ALARM_CONDITION_REPEATS, String.valueOf(alarmResult.getConditionRepeats()));
        }
        if (alarmResult.getConditionDuration() != null) {
            metaData.putValue(DataConstants.ALARM_CONDITION_DURATION, String.valueOf(alarmResult.getConditionDuration()));
        }

        return ScMsg.newMsg()
                .type(msgType)
                .originator(entityId)
                .data(JacksonUtil.toString(alarmResult.getAlarm()))
                .metaData(metaData)
                .build();
    }

    @Override
    public String stringValue() {
        return alarmResult != null ? JacksonUtil.toString(alarmResult) : null;
    }

    @Override
    public boolean isEmpty() {
        return alarmResult == null;
    }

}
