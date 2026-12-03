// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.telemetry.cmd.v2;

import lombok.Data;
import com.sconnect.server.service.ws.WsCmdType;

@Data
public class AlarmStatusUnsubscribeCmd implements UnsubscribeCmd {

    private final int cmdId;

    @Override
    public WsCmdType getType() {
        return WsCmdType.ALARM_STATUS_UNSUBSCRIBE;
    }
}
