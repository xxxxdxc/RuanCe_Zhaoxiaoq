// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.rpc;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

@Data
public class ScSendRpcRequestNodeConfiguration implements NodeConfiguration<ScSendRpcRequestNodeConfiguration> {

    private int timeoutInSeconds;

    @Override
    public ScSendRpcRequestNodeConfiguration defaultConfiguration() {
        ScSendRpcRequestNodeConfiguration configuration = new ScSendRpcRequestNodeConfiguration();
        configuration.setTimeoutInSeconds(60);
        return configuration;
    }
}
