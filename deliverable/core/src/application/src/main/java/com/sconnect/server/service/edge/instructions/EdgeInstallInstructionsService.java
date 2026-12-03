// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.instructions;

import jakarta.servlet.http.HttpServletRequest;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeInstructions;

public interface EdgeInstallInstructionsService {

    EdgeInstructions getInstallInstructions(Edge edge, String installationMethod, HttpServletRequest request);

    void setPlatformEdgeVersion(String version);

}
