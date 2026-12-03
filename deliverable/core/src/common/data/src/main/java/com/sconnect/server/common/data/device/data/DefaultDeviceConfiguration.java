// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.device.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.sconnect.server.common.data.DeviceProfileType;

@Schema(description = "Default device configuration")
@Data
public class DefaultDeviceConfiguration implements DeviceConfiguration {

    private static final long serialVersionUID = -2225378639573611325L;

    @Override
    public DeviceProfileType getType() {
        return DeviceProfileType.DEFAULT;
    }

}
