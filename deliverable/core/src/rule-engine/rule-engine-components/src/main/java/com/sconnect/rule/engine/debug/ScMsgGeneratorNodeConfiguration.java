// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.debug;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.script.ScriptLanguage;

@Data
public class ScMsgGeneratorNodeConfiguration implements NodeConfiguration<ScMsgGeneratorNodeConfiguration> {

    public static final int UNLIMITED_MSG_COUNT = 0;
    public static final String DEFAULT_SCRIPT = "var msg = { temp: 42, humidity: 77 };\n" +
            "var metadata = { data: 40 };\n" +
            "var msgType = \"POST_TELEMETRY_REQUEST\";\n\n" +
            "return { msg: msg, metadata: metadata, msgType: msgType };";

    private int msgCount;
    private int periodInSeconds;
    private String originatorId;
    private EntityType originatorType;
    private ScriptLanguage scriptLang;
    private String jsScript;
    private String scExpressionScript;

    @Override
    public ScMsgGeneratorNodeConfiguration defaultConfiguration() {
        ScMsgGeneratorNodeConfiguration configuration = new ScMsgGeneratorNodeConfiguration();
        configuration.setMsgCount(UNLIMITED_MSG_COUNT);
        configuration.setPeriodInSeconds(1);
        configuration.setOriginatorType(EntityType.RULE_NODE);
        configuration.setScriptLang(ScriptLanguage.SC_EXPRESSION);
        configuration.setJsScript(DEFAULT_SCRIPT);
        configuration.setScExpressionScript(DEFAULT_SCRIPT);
        return configuration;
    }
}
