// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.install;

import org.springframework.boot.ExitCodeGenerator;

public class SconnectInstallException extends RuntimeException implements ExitCodeGenerator {

    public SconnectInstallException(String message, Throwable cause) {
        super(message, cause);
    }

    public int getExitCode() {
        return 1;
    }

}