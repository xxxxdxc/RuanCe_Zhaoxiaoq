// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.simulation;

import com.sconnect.server.common.data.exception.SconnectException;

/** Fixture: simulation service depending on shared contracts only (ARCH-01 positive sample). */
public class SimulationService {

    public void run(String caseId) {
        if (caseId == null) {
            throw new SconnectException("caseId is required");
        }
    }
}
