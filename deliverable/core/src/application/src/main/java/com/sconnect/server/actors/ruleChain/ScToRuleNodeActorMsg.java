// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.ruleChain;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.server.common.msg.ScActorStopReason;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScRuleEngineActorMsg;
import com.sconnect.server.common.msg.queue.RuleNodeException;

@EqualsAndHashCode(callSuper = true)
public abstract class ScToRuleNodeActorMsg extends ScRuleEngineActorMsg {

    @Getter
    private final ScContext ctx;

    public ScToRuleNodeActorMsg(ScContext ctx, ScMsg scMsg) {
        super(scMsg);
        this.ctx = ctx;
    }

    @Override
    public void onScActorStopped(ScActorStopReason reason) {
        String message = reason == ScActorStopReason.STOPPED ? "Rule node stopped" : "Failed to initialize rule node!";
        msg.getCallback().onFailure(new RuleNodeException(message, ctx.getRuleChainName(), ctx.getSelf()));
    }
}
