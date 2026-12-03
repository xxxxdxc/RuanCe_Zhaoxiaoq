// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.device;

import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.dao.device.provision.ProvisionFailedException;
import com.sconnect.server.dao.device.provision.ProvisionRequest;
import com.sconnect.server.dao.device.provision.ProvisionResponse;

public interface DeviceProvisionService {

    ProvisionResponse provisionDevice(ProvisionRequest provisionRequest) throws ProvisionFailedException;

    ProvisionResponse provisionDeviceViaX509Chain(DeviceProfile deviceProfile, ProvisionRequest provisionRequest) throws ProvisionFailedException;
}
