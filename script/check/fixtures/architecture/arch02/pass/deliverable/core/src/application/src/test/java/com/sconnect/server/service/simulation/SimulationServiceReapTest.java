// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.simulation;

import java.io.IOException;

/** Fixture: test stub that starts a fake kernel; src/test is outside ARCH-02 scope. */
public class SimulationServiceReapTest {

    public void startsStub() throws IOException {
        new ProcessBuilder("python", "script/simulation/simulate_worker.py").start();
    }
}
