// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.dashboard;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.UUID;

public interface AiDeviceDashboardService {

    JsonNode generateDashboard(UUID deviceId, JsonNode request, String scAccessToken, String clientOrigin, SecurityUser user);

}
