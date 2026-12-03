// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.deduplication;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

@Data
public class ScMsgDeduplicationNodeConfiguration implements NodeConfiguration<ScMsgDeduplicationNodeConfiguration> {

    private int interval;
    private DeduplicationStrategy strategy;

    // only for DeduplicationStrategy.ALL:
    private String outMsgType;

    // Advanced settings:
    private int maxPendingMsgs;
    private int maxRetries;

    @Override
    public ScMsgDeduplicationNodeConfiguration defaultConfiguration() {
        ScMsgDeduplicationNodeConfiguration configuration = new ScMsgDeduplicationNodeConfiguration();
        configuration.setInterval(60);
        configuration.setStrategy(DeduplicationStrategy.FIRST);
        configuration.setMaxPendingMsgs(100);
        configuration.setMaxRetries(3);
        return configuration;
    }
}
