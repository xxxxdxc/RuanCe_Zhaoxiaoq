// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.ota.DeviceGroupOtaPackage;
import com.sconnect.server.common.data.ota.OtaPackageType;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.UUID;

@Slf4j
@RestController
@ScCoreComponent
@RequestMapping("/api")
public class DeviceGroupOtaPackageController extends BaseController {

    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    @GetMapping(value = "/deviceGroupOtaPackage/{groupId}/{firmwareType}")
    public DeviceGroupOtaPackage getFirmwareById(@PathVariable("groupId") String strGroupId,
                                                 @PathVariable("firmwareType") String strFirmwareType) throws SconnectException {
        checkParameter("groupId", strGroupId);
        checkParameter("firmwareType", strFirmwareType);
        EntityGroupId groupId = new EntityGroupId(toUUID(strGroupId));
        checkEntityGroupId(groupId, Operation.READ);
        return deviceGroupOtaPackageService.findDeviceGroupOtaPackageByGroupIdAndType(groupId, OtaPackageType.valueOf(strFirmwareType));
    }

    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    @PostMapping(value = "/deviceGroupOtaPackage")
    public DeviceGroupOtaPackage saveDeviceGroupOtaPackage(@RequestBody DeviceGroupOtaPackage deviceGroupOtaPackage) throws Exception {
        checkEntityGroupId(deviceGroupOtaPackage.getGroupId(), Operation.WRITE);
        return scDeviceGroupOtaPackageService.saveDeviceGroupOtaPackage(getTenantId(), deviceGroupOtaPackage, getCurrentUser());
    }

    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    @DeleteMapping(value = "/deviceGroupOtaPackage/{id}")
    public void deleteDeviceGroupOtaPackage(@PathVariable("id") String strId) throws SconnectException {
        checkParameter("deviceGroupOtaPackageId", strId);
        UUID id = toUUID(strId);
        DeviceGroupOtaPackage deviceGroupOtaPackage = deviceGroupOtaPackageService.findDeviceGroupOtaPackageById(id);
        checkEntityGroupId(deviceGroupOtaPackage.getGroupId(), Operation.WRITE);
        scDeviceGroupOtaPackageService.deleteDeviceGroupOtaPackage(getTenantId(), deviceGroupOtaPackage);
    }

}
