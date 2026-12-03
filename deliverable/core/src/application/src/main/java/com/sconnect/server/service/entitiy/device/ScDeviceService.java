// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.device;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.NameConflictStrategy;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.security.DeviceCredentials;
import com.sconnect.server.dao.device.claim.ClaimResult;
import com.sconnect.server.dao.device.claim.ReclaimResult;

import java.util.List;

public interface ScDeviceService {

    Device save(Device device, EntityGroup entityGroup) throws Exception;

    Device save(Device device, String accessToken, EntityGroup entityGroup, User user) throws Exception;

    Device save(Device device, String accessToken, List<EntityGroup> entityGroups, User user) throws Exception;

    Device save(Device device, String accessToken, List<EntityGroup> entityGroups, NameConflictStrategy nameConflictStrategy, User user) throws Exception;

    Device saveDeviceWithCredentials(Device device, DeviceCredentials deviceCredentials, EntityGroup entityGroup, User user) throws SconnectException;

    Device saveDeviceWithCredentials(Device device, DeviceCredentials deviceCredentials, List<EntityGroup> entityGroups, User user) throws SconnectException;

    Device saveDeviceWithCredentials(Device device, DeviceCredentials deviceCredentials, List<EntityGroup> entityGroups, NameConflictStrategy nameConflictStrategy, User user) throws SconnectException;

    void delete(Device device, User user);

    void delete(DeviceId deviceId, User user);

    DeviceCredentials getDeviceCredentialsByDeviceId(Device device, User user) throws SconnectException;

    DeviceCredentials updateDeviceCredentials(Device device, DeviceCredentials deviceCredentials, User user) throws SconnectException;

    ListenableFuture<ClaimResult> claimDevice(TenantId tenantId, Device device, CustomerId customerId, String secretKey, User user);

    ListenableFuture<ReclaimResult> reclaimDevice(TenantId tenantId, Device device, User user);

    Device assignDeviceToTenant(Device device, Tenant newTenant, User user);

}
