// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.scenario;

import java.io.IOException;

/** Fixture: scenario service bypasses the adapter with Runtime.exec (ARCH-02 negative sample). */
public class ScenarioRunner {
    public void run(String command) throws IOException {
        int cores = Runtime.getRuntime().availableProcessors();
        Runtime.getRuntime().exec(command);
    }
}
