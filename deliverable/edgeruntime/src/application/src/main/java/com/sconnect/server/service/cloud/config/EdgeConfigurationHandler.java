// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.config;

import com.sconnect.server.common.data.edge.EdgeSettings;
import com.sconnect.server.gen.edge.v1.EdgeConfiguration;

public interface EdgeConfigurationHandler {

    EdgeSettings initAndUpdateEdgeSettings(EdgeConfiguration edgeConfiguration) throws Exception;
    boolean setOrUpdateCustomerId(EdgeConfiguration edgeConfiguration);
}
