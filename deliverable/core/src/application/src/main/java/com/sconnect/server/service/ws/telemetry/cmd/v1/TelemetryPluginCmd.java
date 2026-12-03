// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.telemetry.cmd.v1;

import com.sconnect.server.service.ws.WsCmd;

/**
 * @author Andrew Shvayka
 */
public interface TelemetryPluginCmd extends WsCmd {

    int getCmdId();

    void setCmdId(int cmdId);

    String getKeys();

}
