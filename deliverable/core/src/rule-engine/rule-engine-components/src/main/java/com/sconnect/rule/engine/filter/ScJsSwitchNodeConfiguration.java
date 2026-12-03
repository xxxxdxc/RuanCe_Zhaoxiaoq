// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.script.ScriptLanguage;

@Data
public class ScJsSwitchNodeConfiguration implements NodeConfiguration<ScJsSwitchNodeConfiguration> {

    private static final String DEFAULT_JS_SCRIPT = "function nextRelation(metadata, msg) {\n" +
            "    return ['one','nine'];\n" +
            "}\n" +
            "if(msgType === 'POST_TELEMETRY_REQUEST') {\n" +
            "    return ['two'];\n" +
            "}\n" +
            "return nextRelation(metadata, msg);";

    private static final String DEFAULT_SC_EXPRESSION_SCRIPT = "function nextRelation(metadata, msg) {\n" +
            "    return ['one','nine'];\n" +
            "}\n" +
            "if(msgType == 'POST_TELEMETRY_REQUEST') {\n" +
            "    return ['two'];\n" +
            "}\n" +
            "return nextRelation(metadata, msg);";

    private ScriptLanguage scriptLang;
    private String jsScript;
    private String scExpressionScript;

    @Override
    public ScJsSwitchNodeConfiguration defaultConfiguration() {
        ScJsSwitchNodeConfiguration configuration = new ScJsSwitchNodeConfiguration();
        configuration.setScriptLang(ScriptLanguage.SC_EXPRESSION);
        configuration.setJsScript(DEFAULT_JS_SCRIPT);
        configuration.setScExpressionScript(DEFAULT_SC_EXPRESSION_SCRIPT);
        return configuration;
    }
}
