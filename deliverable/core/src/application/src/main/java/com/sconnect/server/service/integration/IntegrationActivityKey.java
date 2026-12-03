// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import lombok.NonNull;
import lombok.Value;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.TenantId;

@Value
public class IntegrationActivityKey {

    @NonNull TenantId tenantId;
    @NonNull DeviceId deviceId;

}
