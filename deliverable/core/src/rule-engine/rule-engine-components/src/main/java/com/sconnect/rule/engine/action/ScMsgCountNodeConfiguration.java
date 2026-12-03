// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.action;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

@Data
public class ScMsgCountNodeConfiguration implements NodeConfiguration<ScMsgCountNodeConfiguration> {

    private String telemetryPrefix;
    private int interval;

    @Override
    public ScMsgCountNodeConfiguration defaultConfiguration() {
        ScMsgCountNodeConfiguration configuration = new ScMsgCountNodeConfiguration();
        configuration.setInterval(1);
        configuration.setTelemetryPrefix("messageCount");
        return configuration;
    }
}
