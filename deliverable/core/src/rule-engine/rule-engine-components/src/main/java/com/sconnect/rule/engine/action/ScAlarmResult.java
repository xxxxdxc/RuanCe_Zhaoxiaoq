// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.action;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.alarm.AlarmApiCallResult;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ScAlarmResult {

    boolean isCreated;
    boolean isUpdated;
    boolean isSeverityUpdated;
    boolean isCleared;
    Alarm alarm;

    Long conditionRepeats;
    Long conditionDuration;

    public ScAlarmResult(boolean isCreated, boolean isUpdated, boolean isCleared, Alarm alarm) {
        this.isCreated = isCreated;
        this.isUpdated = isUpdated;
        this.isCleared = isCleared;
        this.alarm = alarm;
    }

    public static ScAlarmResult fromAlarmResult(AlarmApiCallResult result) {
        boolean isSeverityChanged = result.isSeverityChanged();
        return ScAlarmResult.builder()
                .isCreated(result.isCreated())
                .isUpdated(result.isModified() && !isSeverityChanged)
                .isSeverityUpdated(isSeverityChanged)
                .isCleared(result.isCleared())
                .alarm(result.getAlarm())
                .build();
    }

}
