// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ws.log.cmd;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.service.ws.WsCmd;
import com.sconnect.server.service.ws.WsCmdType;
import com.sconnect.server.service.ws.telemetry.cmd.v2.UnsubscribeCmd;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LogsUnsubscribeCmd implements UnsubscribeCmd, WsCmd {

    private int cmdId;

    @Override
    public WsCmdType getType() {
        return WsCmdType.LOGS_UNSUBSCRIBE;
    }
}
