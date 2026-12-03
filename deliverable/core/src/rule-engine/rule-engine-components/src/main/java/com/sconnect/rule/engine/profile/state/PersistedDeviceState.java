// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.profile.state;

import lombok.Data;

import java.util.Map;

@Data
@Deprecated
public class PersistedDeviceState {

    Map<String, PersistedAlarmState> alarmStates;

}
