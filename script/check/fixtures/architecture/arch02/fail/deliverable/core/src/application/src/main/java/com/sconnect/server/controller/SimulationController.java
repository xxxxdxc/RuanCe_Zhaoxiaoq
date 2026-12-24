// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import java.io.IOException;

/** Fixture: controller starts the kernel directly (ARCH-02 negative sample). */
public class SimulationController {
    public void start() throws IOException {
        new ProcessBuilder("python", "script/simulation/simulate_worker.py").start();
    }
}
