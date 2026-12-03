// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.iot_hub;

import lombok.Data;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;

@Data
public class CalculatedFieldInstalledItemDescriptor implements IotHubInstalledItemDescriptor {

    private CalculatedFieldId calculatedFieldId;
    private EntityId entityId;

}
