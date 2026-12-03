// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.solutions.data;

import lombok.Data;
import com.sconnect.server.common.data.security.DeviceCredentials;

@Data
public class DeviceCredentialsInfo {

    String name;
    String type;
    DeviceCredentials credentials;
    String customerName;
    boolean gateway;

}
