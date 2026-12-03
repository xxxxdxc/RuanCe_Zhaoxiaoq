// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.telemetry.cmd.v2;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import com.sconnect.server.common.data.query.AlarmCountQuery;
import com.sconnect.server.service.ws.WsCmdType;

public class AlarmCountCmd extends DataCmd {

    @Getter
    private final AlarmCountQuery query;

    @JsonCreator
    public AlarmCountCmd(@JsonProperty("cmdId") int cmdId,
                         @JsonProperty("query") AlarmCountQuery query) {
        super(cmdId);
        this.query = query;
    }

    @Override
    public WsCmdType getType() {
        return WsCmdType.ALARM_COUNT;
    }
}
