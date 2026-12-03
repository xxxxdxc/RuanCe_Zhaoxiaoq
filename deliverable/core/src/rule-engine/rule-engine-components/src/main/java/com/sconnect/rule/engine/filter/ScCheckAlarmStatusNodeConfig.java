// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.alarm.AlarmStatus;

import java.util.Arrays;
import java.util.List;

@Data
public class ScCheckAlarmStatusNodeConfig implements NodeConfiguration<ScCheckAlarmStatusNodeConfig> {

    private List<AlarmStatus> alarmStatusList;

    @Override
    public ScCheckAlarmStatusNodeConfig defaultConfiguration() {
        var config = new ScCheckAlarmStatusNodeConfig();
        config.setAlarmStatusList(Arrays.asList(AlarmStatus.ACTIVE_ACK, AlarmStatus.ACTIVE_UNACK));
        return config;
    }

}
