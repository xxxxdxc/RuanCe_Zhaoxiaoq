// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.secure;

import lombok.Data;
import com.sconnect.server.common.transport.auth.ValidateDeviceCredentialsResponse;

import java.io.Serializable;

@Data
public class ScX509DtlsSessionInfo implements Serializable {

    private final String x509CommonName;
    private final ValidateDeviceCredentialsResponse credentials;

}
