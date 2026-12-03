// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.action;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.msg.ScMsgType;

@Data
public class ScDeviceStateNodeConfiguration implements NodeConfiguration<ScDeviceStateNodeConfiguration> {

    private ScMsgType event;

    @Override
    public ScDeviceStateNodeConfiguration defaultConfiguration() {
        var config = new ScDeviceStateNodeConfiguration();
        config.setEvent(ScMsgType.ACTIVITY_EVENT);
        return config;
    }

}
