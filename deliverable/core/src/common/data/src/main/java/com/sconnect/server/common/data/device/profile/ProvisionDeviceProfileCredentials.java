// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.device.profile;

import lombok.Data;

@Data
public class ProvisionDeviceProfileCredentials {
    private final String provisionDeviceKey;
    private final String provisionDeviceSecret;
}
