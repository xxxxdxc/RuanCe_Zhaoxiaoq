// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

import lombok.Getter;

public class ScActorNotRegisteredException extends RuntimeException {

    @Getter
    private ScActorId target;

    public ScActorNotRegisteredException(ScActorId target, String message) {
        super(message);
        this.target = target;
    }
}
