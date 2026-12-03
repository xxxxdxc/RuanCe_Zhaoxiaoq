// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.msg.queue;

/**
 * The values of the {@code service.type} property.
 *
 * <p>These strings are the contract between the environment files under
 * {@code script/deploy/env} and the Spring beans that a process may load: the
 * gating annotations compare {@code ${service.type:null}} against them. They used
 * to be copy-pasted into every annotation, which is how a rename ended up with a
 * condition that no process could satisfy; a bean then silently did not load and
 * the process started without the piece it needed.
 *
 * <p>Keep this the only place that spells the values out:
 * <ul>
 *   <li>annotations use a constant expression such as
 *       {@code "'${service.type:null}'=='" + ScServiceTypes.CORE + "'"};</li>
 *   <li>code compares against {@link ServiceType} instead of a string;</li>
 *   <li>{@code script/check/service-types.sh} fails the build when a raw value
 *       reappears in a condition.</li>
 * </ul>
 */
public final class ScServiceTypes {

    /** Single JVM running every role: API, rule engine, edge and integrations. */
    public static final String MONOLITH = "monolith";

    /** The core process: REST API, rule engine and edge coordination. */
    public static final String CORE = "sc-core";

    public static final String RULE_ENGINE = "sc-rule-engine";

    public static final String TRANSPORT = "sc-transport";

    public static final String INTEGRATION_EXECUTOR = "sc-integration-executor";

    /**
     * Legacy alias of {@link #INTEGRATION_EXECUTOR}.
     *
     * <p>Two beans in the CoAP module still compare against it and it is mapped in
     * {@link ServiceType#of(String)} so that a process configured with it keeps
     * working.
     */
    public static final String INTEGRATION = "sc-integration";

    public static final String REPORT = "sc-report";

    public static final String VERSION_CONTROL_EXECUTOR = "sc-versioncontrol-executor";

    public static final String JS_EXECUTOR = "js-executor";

    public static final String EDGE_QUERY = "edgequery";

    public static final String TASK_PROCESSOR = "task-processor";

    private ScServiceTypes() {
    }

}
