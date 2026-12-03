// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.data;

import lombok.Getter;

public enum ApiFeature {
    TRANSPORT("transportApiState", "Device API"),
    DB("dbApiState", "Telemetry persistence"),
    RE("ruleEngineApiState", "Rule Engine execution"),
    JS("jsExecutionApiState", "JavaScript functions execution"),
    SC_EXPRESSION("scExpressionExecutionApiState", "ScExpression functions execution"),
    EMAIL("emailApiState", "Email messages"),
    SMS("smsApiState", "SMS messages"),
    ALARM("alarmApiState", "Alarms"),
    REPORT("reportApiState", "Reports"),
    AI("aiApiState", "AI");

    @Getter
    private final String apiStateKey;
    @Getter
    private final String label;

    ApiFeature(String apiStateKey, String label) {
        this.apiStateKey = apiStateKey;
        this.label = label;
    }

}
