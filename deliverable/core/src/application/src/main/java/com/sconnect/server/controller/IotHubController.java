// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.controller;

import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletRequest;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.iot_hub.DeviceInstalledItemDescriptor;
import com.sconnect.server.common.data.iot_hub.IotHubInstalledItem;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.sconnect.server.common.data.id.IotHubInstalledItemId;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.dao.device.DeviceConnectivityService;
import com.sconnect.server.dao.iot_hub.IotHubInstalledItemService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.security.system.SystemSecurityService;
import com.sconnect.server.service.iot_hub.InstallItemVersionResult;
import com.sconnect.server.service.iot_hub.InstallPlan;
import com.sconnect.server.service.iot_hub.InstallPlanResult;
import com.sconnect.server.service.iot_hub.UpdateItemVersionResult;
import com.sconnect.server.service.iot_hub.IotHubService;

@Hidden
@RestController
@ScCoreComponent
@RequestMapping("/api/iot-hub")
@RequiredArgsConstructor
@Slf4j
public class IotHubController extends BaseController {

    private final IotHubService iotHubService;
    private final IotHubInstalledItemService iotHubInstalledItemService;
    private final DeviceConnectivityService deviceConnectivityService;
    private final SystemSecurityService systemSecurityService;

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/versions/{versionId}/install")
    @ResponseBody
    public InstallItemVersionResult installItemVersion(@PathVariable String versionId,
                                                         @RequestBody(required = false) JsonNode data,
                                                         HttpServletRequest request) throws SconnectException {
        checkAllPermissions();
        return iotHubService.installItemVersion(getCurrentUser(), versionId, data, request);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/versions/{versionId}/installPlan")
    @ResponseBody
    public InstallPlan resolveInstallPlan(@PathVariable String versionId) throws SconnectException {
        checkAllPermissions();
        return iotHubService.resolveInstallPlan(getCurrentUser(), versionId);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/installPlan")
    @ResponseBody
    public InstallPlanResult installPlan(@RequestBody InstallPlanRequest body,
                                         HttpServletRequest request) throws SconnectException {
        checkAllPermissions();
        return iotHubService.installPlan(getCurrentUser(), body.plan(), body.data(), request);
    }

    public record InstallPlanRequest(InstallPlan plan, JsonNode data) {}

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/device/register")
    @ResponseBody
    public InstallItemVersionResult registerDeviceInstall(
            @RequestParam String versionId,
            @RequestBody JsonNode body) throws SconnectException {
        checkAllPermissions();
        DeviceInstalledItemDescriptor descriptor = JacksonUtil.treeToValue(body, DeviceInstalledItemDescriptor.class);
        return iotHubService.registerDeviceInstall(getCurrentUser(), versionId, descriptor);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/installedItems/{installedItemId}/update/{versionId}")
    @ResponseBody
    public UpdateItemVersionResult updateItemVersion(@PathVariable UUID installedItemId,
                                                     @PathVariable String versionId,
                                                     @RequestParam(required = false, defaultValue = "false") boolean force,
                                                     HttpServletRequest request) throws SconnectException {
        checkAllPermissions();
        return iotHubService.updateItemVersion(getCurrentUser(), new IotHubInstalledItemId(installedItemId), versionId, force, request);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/installedItems")
    @ResponseBody
    public PageData<IotHubInstalledItem> getInstalledItems(@RequestParam int pageSize,
                                                           @RequestParam int page,
                                                           @RequestParam(required = false) String textSearch,
                                                           @RequestParam(required = false) String sortProperty,
                                                           @RequestParam(required = false) String sortOrder,
                                                           @RequestParam(required = false) List<String> itemTypes,
                                                           @RequestParam(required = false) UUID itemId) throws SconnectException {
        checkAllPermissions();
        PageLink pageLink = createPageLink(pageSize, page, textSearch, sortProperty, sortOrder);
        return iotHubInstalledItemService.findByTenantId(getTenantId(), itemTypes, itemId, pageLink);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/installedItems/count")
    @ResponseBody
    public long getInstalledItemsCount(@RequestParam(required = false) String itemType) throws SconnectException {
        checkAllPermissions();
        return iotHubInstalledItemService.countByTenantId(getTenantId(), itemType);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/installedItems/itemIds")
    @ResponseBody
    public List<UUID> getInstalledItemIds() throws SconnectException {
        checkAllPermissions();
        return iotHubInstalledItemService.findInstalledItemIdsByTenantId(getTenantId());
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/installedItems/counts")
    @ResponseBody
    public Map<UUID, Long> getInstalledItemCounts(@RequestParam String itemType) throws SconnectException {
        checkAllPermissions();
        return iotHubInstalledItemService.findInstalledItemCounts(getTenantId(), itemType);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @DeleteMapping("/installedItems/{installedItemId}")
    @ResponseBody
    public void deleteInstalledItem(@PathVariable UUID installedItemId) throws SconnectException {
        checkAllPermissions();
        iotHubService.deleteInstalledItem(getCurrentUser(), new IotHubInstalledItemId(installedItemId));
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/connectivity")
    @ResponseBody
    public JsonNode getConnectivitySettings(HttpServletRequest request) throws Exception {
        checkAllPermissions();
        String baseUrl = systemSecurityService.getBaseUrl(getTenantId(), getCurrentUser().getCustomerId(), request);
        return deviceConnectivityService.getConnectivityInfo(baseUrl);
    }

    private void checkAllPermissions() throws SconnectException {
        if (!getCurrentUser().getUserPermissions().hasGenericPermission(Resource.ALL, Operation.ALL)) {
            throw new SconnectException("You don't have permissions to use solution templates!",
                    SconnectErrorCode.PERMISSION_DENIED);
        }
    }
}
