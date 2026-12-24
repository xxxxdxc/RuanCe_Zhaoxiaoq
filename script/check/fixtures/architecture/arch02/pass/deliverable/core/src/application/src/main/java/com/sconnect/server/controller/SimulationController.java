// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import com.sconnect.server.service.simulation.SimulationService;

/** Fixture: controller reaches the kernel only through the simulation service (ARCH-02 positive sample). */
public class SimulationController {

    private final SimulationService simulationService = new SimulationService();

    public void run(String caseId) {
        simulationService.run(caseId);
    }
}
