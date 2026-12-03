// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.action;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.script.ScriptLanguage;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScClearAlarmNodeConfiguration extends ScAbstractAlarmNodeConfiguration implements NodeConfiguration<ScClearAlarmNodeConfiguration> {

    @Override
    public ScClearAlarmNodeConfiguration defaultConfiguration() {
        ScClearAlarmNodeConfiguration configuration = new ScClearAlarmNodeConfiguration();
        configuration.setScriptLang(ScriptLanguage.SC_EXPRESSION);
        configuration.setAlarmDetailsBuildJs(ALARM_DETAILS_BUILD_JS_TEMPLATE);
        configuration.setAlarmDetailsBuildScExpression(ALARM_DETAILS_BUILD_SC_EXPRESSION_TEMPLATE);
        configuration.setAlarmType("General Alarm");
        return configuration;
    }
}
