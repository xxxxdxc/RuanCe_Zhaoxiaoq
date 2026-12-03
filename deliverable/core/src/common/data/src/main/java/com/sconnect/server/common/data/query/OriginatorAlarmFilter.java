// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.query;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.alarm.AlarmSeverity;
import com.sconnect.server.common.data.id.EntityId;

import java.util.List;

@NoArgsConstructor
@AllArgsConstructor
@Getter
public class OriginatorAlarmFilter {
    private EntityId originatorId;
    private List<String> typeList;
    private List<AlarmSeverity> severityList;
}
