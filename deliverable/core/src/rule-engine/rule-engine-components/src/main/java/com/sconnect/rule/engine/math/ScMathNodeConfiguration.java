// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.math;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

import java.util.List;

@Data
public class ScMathNodeConfiguration implements NodeConfiguration<ScMathNodeConfiguration> {

    private ScRuleNodeMathFunctionType operation;
    private List<ScMathArgument> arguments;
    private String customFunction;
    private ScMathResult result;

    @Override
    public ScMathNodeConfiguration defaultConfiguration() {
        ScMathNodeConfiguration configuration = new ScMathNodeConfiguration();
        configuration.setOperation(ScRuleNodeMathFunctionType.CUSTOM);
        configuration.setCustomFunction("(x - 32) / 1.8");
        configuration.setArguments(List.of(new ScMathArgument("x", ScMathArgumentType.MESSAGE_BODY, "temperature")));
        configuration.setResult(new ScMathResult(ScMathArgumentType.MESSAGE_BODY, "temperatureCelsius", 2, false, false, null));
        return configuration;
    }
}