// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.profile.state;

import lombok.Data;
import com.sconnect.server.common.data.alarm.AlarmSeverity;

import java.util.Map;

@Data
@Deprecated
public class PersistedAlarmState {

    private Map<AlarmSeverity, PersistedAlarmRuleState> createRuleStates;
    private PersistedAlarmRuleState clearRuleState;

}
