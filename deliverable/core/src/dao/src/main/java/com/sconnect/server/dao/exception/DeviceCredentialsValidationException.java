// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.exception;

import com.sconnect.server.exception.DataValidationException;

public class DeviceCredentialsValidationException extends DataValidationException {

    public DeviceCredentialsValidationException(String message) {
        super(message);
    }

}
