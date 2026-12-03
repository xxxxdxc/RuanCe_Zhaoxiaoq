// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

public class ScActorException extends Exception {

    private static final long serialVersionUID = 8209771144711980882L;

    public ScActorException(String message, Throwable cause) {
        super(message, cause);
    }
}
