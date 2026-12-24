// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.simulation;

import java.io.IOException;

/**
 * Fixture: the approved kernel adapter (ARCH-02 whitelist, ADR-0003).
 *
 * <p>Starting the Python kernel is allowed only here; the whitelist entry is the
 * script constant KERNEL_ADAPTER_WHITELIST in script/check/architecture.py.
 */
public class SimulationService {

    private String scriptPath = "script/simulation/simulate_worker.py";

    public void run(String caseId) {
        // Fixture stub: accepts a case id from the controller.
    }

    public void start() throws IOException {
        ProcessBuilder builder = new ProcessBuilder("python", scriptPath);
        Runtime.getRuntime().exec(new String[] {"python", scriptPath});
        builder.start();
    }
}
