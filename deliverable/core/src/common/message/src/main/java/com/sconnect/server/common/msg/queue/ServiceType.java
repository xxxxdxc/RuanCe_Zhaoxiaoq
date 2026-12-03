// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.msg.queue;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

@RequiredArgsConstructor
@Getter
public enum ServiceType {

    SC_CORE("SConnect Core"),
    SC_RULE_ENGINE("SConnect Rule Engine"),
    SC_TRANSPORT("SConnect Transport"),
    JS_EXECUTOR("JS Executor"),
    SC_INTEGRATION_EXECUTOR("SConnect Integration Executor"),
    SC_VC_EXECUTOR("SConnect VC Executor"),
    EDGEQUERY("SConnect Entity Data Query Service"),
    TASK_PROCESSOR("Task Processor"),
    SC_REPORT("SConnect Report Service");

    private final String label;

    /**
     * Configuration values that do not upper-case into an enum constant.
     *
     * <p>{@code monolith} runs every role in one JVM, and the two aliases predate
     * the current names; without this table those processes fail at startup with a
     * raw {@code IllegalArgumentException} that says nothing about the property.
     */
    private static final Map<String, ServiceType> ALIASES = new LinkedHashMap<>();

    static {
        ALIASES.put(ScServiceTypes.MONOLITH, SC_CORE);
        ALIASES.put(ScServiceTypes.INTEGRATION, SC_INTEGRATION_EXECUTOR);
        ALIASES.put(ScServiceTypes.VERSION_CONTROL_EXECUTOR, SC_VC_EXECUTOR);
    }

    public static ServiceType of(String serviceType) {
        if (serviceType == null || serviceType.isBlank()) {
            throw new IllegalArgumentException("service.type is not set; expected one of " + knownValues());
        }
        ServiceType alias = ALIASES.get(serviceType.trim().toLowerCase());
        if (alias != null) {
            return alias;
        }
        try {
            return ServiceType.valueOf(serviceType.trim().replace("-", "_").toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Unknown service.type '" + serviceType + "'; expected one of " + knownValues(), e);
        }
    }

    private static String knownValues() {
        return String.join(", ", ALIASES.keySet()) + " or any ServiceType name";
    }

}
