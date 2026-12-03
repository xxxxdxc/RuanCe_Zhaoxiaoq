// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.ota.group;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.ota.DeviceGroupOtaPackage;
import com.sconnect.server.dao.ota.DeviceGroupOtaPackageService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;
import com.sconnect.server.dao.ota.OtaPackageStateService;

import java.util.Optional;

@Slf4j
@Service
@ScCoreComponent
@AllArgsConstructor
public class DefaultScDeviceGroupOtaPackageService extends AbstractScEntityService implements ScDeviceGroupOtaPackageService {

    private final OtaPackageStateService otaPackageStateService;
    private final DeviceGroupOtaPackageService deviceGroupOtaPackageService;

    @Override
    public DeviceGroupOtaPackage saveDeviceGroupOtaPackage(TenantId tenantId, DeviceGroupOtaPackage deviceGroupOtaPackage, User user) throws Exception {
        DeviceGroupOtaPackage oldDeviceGroupOtaPackage = Optional.ofNullable(deviceGroupOtaPackage.getId())
                .map(deviceGroupOtaPackageService::findDeviceGroupOtaPackageById).orElse(null);

        DeviceGroupOtaPackage savedDeviceGroupOtaPackage = deviceGroupOtaPackageService.saveDeviceGroupOtaPackage(tenantId, deviceGroupOtaPackage);
        otaPackageStateService.update(tenantId, savedDeviceGroupOtaPackage, oldDeviceGroupOtaPackage);
        autoCommit(user, EntityType.DEVICE, savedDeviceGroupOtaPackage.getGroupId());
        return savedDeviceGroupOtaPackage;
    }

    @Override
    public void deleteDeviceGroupOtaPackage(TenantId tenantId, DeviceGroupOtaPackage deviceGroupOtaPackage) {
        deviceGroupOtaPackageService.deleteDeviceGroupOtaPackage(tenantId, deviceGroupOtaPackage);
        otaPackageStateService.update(tenantId, null, deviceGroupOtaPackage);
    }

}
