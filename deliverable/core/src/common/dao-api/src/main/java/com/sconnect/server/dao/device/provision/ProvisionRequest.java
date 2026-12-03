// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.device.provision;

import lombok.AllArgsConstructor;
import lombok.Data;
import com.sconnect.server.common.data.device.credentials.ProvisionDeviceCredentialsData;
import com.sconnect.server.common.data.device.profile.ProvisionDeviceProfileCredentials;
import com.sconnect.server.common.data.security.DeviceCredentialsType;

@Data
@AllArgsConstructor
public class ProvisionRequest {
    private String deviceName;
    private DeviceCredentialsType credentialsType;
    private ProvisionDeviceCredentialsData credentialsData;
    private ProvisionDeviceProfileCredentials credentials;
    private Boolean gateway;
}
