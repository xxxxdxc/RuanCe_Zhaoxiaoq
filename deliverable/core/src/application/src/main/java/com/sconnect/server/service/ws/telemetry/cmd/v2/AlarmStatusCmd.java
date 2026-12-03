// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.telemetry.cmd.v2;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.alarm.AlarmSeverity;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.service.ws.WsCmd;
import com.sconnect.server.service.ws.WsCmdType;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AlarmStatusCmd implements WsCmd {

    private int cmdId;
    private EntityId originatorId;
    private List<String> typeList;
    private List<AlarmSeverity> severityList;

    @Override
    public WsCmdType getType() {
        return WsCmdType.ALARM_STATUS;
    }
}
