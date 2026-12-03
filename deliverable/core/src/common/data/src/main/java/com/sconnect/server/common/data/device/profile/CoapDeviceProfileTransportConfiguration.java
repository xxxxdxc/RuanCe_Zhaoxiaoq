// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.device.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.sconnect.server.common.data.DeviceTransportType;
import com.sconnect.server.common.data.device.data.PowerSavingConfiguration;

@Schema
@Data
public class CoapDeviceProfileTransportConfiguration implements DeviceProfileTransportConfiguration {

    @Schema(implementation = CoapDeviceTypeConfiguration.class)
    private CoapDeviceTypeConfiguration coapDeviceTypeConfiguration;
    @Schema
    private PowerSavingConfiguration clientSettings;

    @Override
    public DeviceTransportType getType() {
        return DeviceTransportType.COAP;
    }

    public CoapDeviceTypeConfiguration getCoapDeviceTypeConfiguration() {
        if (coapDeviceTypeConfiguration != null) {
            return coapDeviceTypeConfiguration;
        } else {
            return new DefaultCoapDeviceTypeConfiguration();
        }
    }
}