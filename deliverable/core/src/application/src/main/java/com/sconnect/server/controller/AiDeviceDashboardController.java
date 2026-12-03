// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.dao.service.validator.DashboardDataValidator;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ai.dashboard.AiDeviceDashboardService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.system.SystemSecurityService;

import java.util.UUID;

import static com.sconnect.server.config.SconnectSecurityConfiguration.AUTHORIZATION_HEADER;

@RequiredArgsConstructor
@RestController
@ScCoreComponent
@RequestMapping("/api/ai/devices")
class AiDeviceDashboardController extends BaseController {

    private final AiDeviceDashboardService aiDeviceDashboardService;
    private final DashboardDataValidator dashboardDataValidator;
    private final SystemSecurityService systemSecurityService;

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/{deviceId}/dashboard")
    JsonNode generateDashboard(
            @PathVariable UUID deviceId,
            @RequestBody JsonNode request,
            @RequestHeader(AUTHORIZATION_HEADER) String scAccessToken,
            HttpServletRequest httpRequest
    ) throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.WRITE);
        checkDeviceId(new DeviceId(deviceId), Operation.READ, Operation.READ_ATTRIBUTES, Operation.READ_TELEMETRY);
        accessControlService.checkPermission(user, Resource.DASHBOARD, Operation.CREATE);
        dashboardDataValidator.validateMaxDashboardsPerTenant(user.getTenantId());
        return aiDeviceDashboardService.generateDashboard(deviceId, request, scAccessToken, systemSecurityService.getBaseUrl(user.getTenantId(), user.getCustomerId(), httpRequest), user);
    }

}
