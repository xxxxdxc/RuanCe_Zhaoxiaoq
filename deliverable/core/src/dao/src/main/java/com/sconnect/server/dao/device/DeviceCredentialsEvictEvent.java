// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.device;

import lombok.Data;

@Data
public class DeviceCredentialsEvictEvent {

    private final String newCredentialsId;
    private final String oldCredentialsId;

}
