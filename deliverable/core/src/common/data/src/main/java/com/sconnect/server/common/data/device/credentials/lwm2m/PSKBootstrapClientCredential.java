// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.device.credentials.lwm2m;

public class PSKBootstrapClientCredential extends AbstractLwM2MBootstrapClientCredentialWithKeys {

    @Override
    public LwM2MSecurityMode getSecurityMode() {
        return LwM2MSecurityMode.PSK;
    }
}
