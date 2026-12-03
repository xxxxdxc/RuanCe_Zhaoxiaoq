// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

@ToString
@EqualsAndHashCode
public abstract class ScRuleEngineActorMsg implements ScActorMsg {

    @Getter
    protected final ScMsg msg;

    public ScRuleEngineActorMsg(ScMsg msg) {
        this.msg = msg;
    }
}
