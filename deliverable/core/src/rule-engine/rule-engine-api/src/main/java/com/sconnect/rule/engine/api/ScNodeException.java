// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api;

import lombok.Getter;
import com.sconnect.common.util.RecoveryAware;

public class ScNodeException extends Exception implements RecoveryAware {

    @Getter
    private final boolean unrecoverable;

    public ScNodeException(String message) {
        this(message, false);
    }

    public ScNodeException(String message, boolean unrecoverable) {
        super(message);
        this.unrecoverable = unrecoverable;
    }

    public ScNodeException(Exception e) {
        this(e, false);
    }

    public ScNodeException(Exception e, boolean unrecoverable) {
        super(e);
        this.unrecoverable = unrecoverable;
    }

}
