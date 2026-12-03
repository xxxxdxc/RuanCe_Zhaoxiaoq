// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.stats;

public enum StatsType {
    RULE_ENGINE("ruleEngine"),
    CORE("core"),
    TRANSPORT("transport"),
    JS_INVOKE("jsInvoke"),
    SC_EXPRESSION_INVOKE("scExpressionInvoke"),
    RATE_EXECUTOR("rateExecutor"),
    INTEGRATION("integration"),
    HOUSEKEEPER("housekeeper"),
    EDGE("edge"),
    EDGEQUERY("edgeQuery");

    private final String name;

    StatsType(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

}
