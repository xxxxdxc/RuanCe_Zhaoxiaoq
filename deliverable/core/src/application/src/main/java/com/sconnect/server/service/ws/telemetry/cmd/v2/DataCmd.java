// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.telemetry.cmd.v2;

import lombok.Data;
import lombok.Getter;
import com.sconnect.server.service.ws.WsCmd;

@Data
public abstract class DataCmd implements WsCmd {

    @Getter
    private final int cmdId;

    public DataCmd(int cmdId) {
        this.cmdId = cmdId;
    }

}
