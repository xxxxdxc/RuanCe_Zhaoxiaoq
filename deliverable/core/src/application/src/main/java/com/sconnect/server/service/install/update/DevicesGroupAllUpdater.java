// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.install.update;

import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.dao.device.DeviceService;
import com.sconnect.server.dao.group.EntityGroupService;

class DevicesGroupAllUpdater extends EntityGroupAllPaginatedUpdater<DeviceId, Device> {

    private final DeviceService deviceService;

    public DevicesGroupAllUpdater(DeviceService deviceService, CustomerService customerService,
                                  EntityGroupService entityGroupService, EntityGroup groupAll, boolean fetchAllTenantEntities) {
        super(customerService,
                entityGroupService,
                groupAll,
                fetchAllTenantEntities,
                deviceService::findDevicesByTenantId,
                deviceService::findDevicesByTenantIdAndIdsAsync,
                entityId -> new DeviceId(entityId.getId()),
                Device::getId);
        this.deviceService = deviceService;
    }

    @Override
    protected void unassignFromCustomer(Device entity) {
        entity.setCustomerId(new CustomerId(CustomerId.NULL_UUID));
        deviceService.saveDevice(entity);
    }

    @Override
    protected String getName() {
        return "Devices group all updater";
    }
}
