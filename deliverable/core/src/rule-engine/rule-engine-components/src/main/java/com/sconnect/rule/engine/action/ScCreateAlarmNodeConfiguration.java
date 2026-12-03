// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.action;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.alarm.AlarmSeverity;
import com.sconnect.server.common.data.script.ScriptLanguage;
import com.sconnect.server.common.data.validation.NoXss;

import java.util.Collections;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScCreateAlarmNodeConfiguration extends ScAbstractAlarmNodeConfiguration implements NodeConfiguration<ScCreateAlarmNodeConfiguration> {

    @NoXss
    private String severity;
    private boolean propagate;
    private boolean propagateToOwner;
    private boolean propagateToOwnerHierarchy;
    private boolean propagateToTenant;
    private boolean useMessageAlarmData;
    private boolean overwriteAlarmDetails = true;
    private boolean dynamicSeverity;

    private List<String> relationTypes;

    @Override
    public ScCreateAlarmNodeConfiguration defaultConfiguration() {
        ScCreateAlarmNodeConfiguration configuration = new ScCreateAlarmNodeConfiguration();
        configuration.setScriptLang(ScriptLanguage.SC_EXPRESSION);
        configuration.setAlarmDetailsBuildJs(ALARM_DETAILS_BUILD_JS_TEMPLATE);
        configuration.setAlarmDetailsBuildScExpression(ALARM_DETAILS_BUILD_SC_EXPRESSION_TEMPLATE);
        configuration.setAlarmType("General Alarm");
        configuration.setSeverity(AlarmSeverity.CRITICAL.name());
        configuration.setPropagate(false);
        configuration.setPropagateToOwner(false);
        configuration.setPropagateToOwnerHierarchy(false);
        configuration.setPropagateToTenant(false);
        configuration.setUseMessageAlarmData(false);
        configuration.setOverwriteAlarmDetails(false);
        configuration.setRelationTypes(Collections.emptyList());
        configuration.setDynamicSeverity(false);
        return configuration;
    }

}
