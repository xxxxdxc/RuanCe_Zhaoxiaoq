// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.flow;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

@Data
public class ScRuleChainInputNodeConfiguration implements NodeConfiguration<ScRuleChainInputNodeConfiguration> {

    private String ruleChainId;
    private boolean forwardMsgToDefaultRuleChain;

    @Override
    public ScRuleChainInputNodeConfiguration defaultConfiguration() {
        ScRuleChainInputNodeConfiguration configuration = new ScRuleChainInputNodeConfiguration();
        configuration.setForwardMsgToDefaultRuleChain(false);
        return configuration;
    }

}
