// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.transform;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.script.ScriptLanguage;

@Data
public class ScTransformMsgNodeConfiguration implements NodeConfiguration<ScTransformMsgNodeConfiguration> {

    private ScriptLanguage scriptLang;
    private String jsScript;
    private String scExpressionScript;

    @Override
    public ScTransformMsgNodeConfiguration defaultConfiguration() {
        ScTransformMsgNodeConfiguration configuration = new ScTransformMsgNodeConfiguration();
        configuration.setScriptLang(ScriptLanguage.SC_EXPRESSION);
        configuration.setJsScript("return {msg: msg, metadata: metadata, msgType: msgType};");
        configuration.setScExpressionScript("return {msg: msg, metadata: metadata, msgType: msgType};");
        return configuration;
    }
}
