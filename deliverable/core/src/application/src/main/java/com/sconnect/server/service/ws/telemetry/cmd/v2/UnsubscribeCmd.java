// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.telemetry.cmd.v2;

import com.sconnect.server.service.ws.WsCmd;

public interface UnsubscribeCmd extends WsCmd {

    int getCmdId();

}
