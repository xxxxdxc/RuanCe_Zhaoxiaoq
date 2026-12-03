// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.device.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.DeviceProfileProvisionType;

@Schema
@Data
@NoArgsConstructor
public class X509CertificateChainProvisionConfiguration implements DeviceProfileProvisionConfiguration {

    private String provisionDeviceSecret;
    private String certificateRegExPattern;
    private boolean allowCreateNewDevicesByX509Certificate;

    @Override
    public DeviceProfileProvisionType getType() {
        return DeviceProfileProvisionType.X509_CERTIFICATE_CHAIN;
    }

}
