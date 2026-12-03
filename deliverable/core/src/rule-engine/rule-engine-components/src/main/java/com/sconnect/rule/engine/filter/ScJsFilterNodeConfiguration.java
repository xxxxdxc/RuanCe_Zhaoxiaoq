// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.script.ScriptLanguage;

@Data
public class ScJsFilterNodeConfiguration implements NodeConfiguration<ScJsFilterNodeConfiguration> {

    private ScriptLanguage scriptLang;
    private String jsScript;
    private String scExpressionScript;

    @Override
    public ScJsFilterNodeConfiguration defaultConfiguration() {
        ScJsFilterNodeConfiguration configuration = new ScJsFilterNodeConfiguration();
        configuration.setScriptLang(ScriptLanguage.SC_EXPRESSION);
        configuration.setJsScript("return msg.temperature > 20;");
        configuration.setScExpressionScript("return msg.temperature > 20;");
        return configuration;
    }
}
