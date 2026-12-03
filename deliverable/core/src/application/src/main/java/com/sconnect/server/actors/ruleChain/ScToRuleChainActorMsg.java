// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.ruleChain;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.msg.ScActorStopReason;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScRuleEngineActorMsg;
import com.sconnect.server.common.msg.aware.RuleChainAwareMsg;
import com.sconnect.server.common.msg.queue.RuleEngineException;

@EqualsAndHashCode(callSuper = true)
@ToString
public abstract class ScToRuleChainActorMsg extends ScRuleEngineActorMsg implements RuleChainAwareMsg {

    @Getter
    private final RuleChainId target;

    public ScToRuleChainActorMsg(ScMsg msg, RuleChainId target) {
        super(msg);
        this.target = target;
    }

    @Override
    public RuleChainId getRuleChainId() {
        return target;
    }

    @Override
    public void onScActorStopped(ScActorStopReason reason) {
        String message = reason == ScActorStopReason.STOPPED ? String.format("Rule chain [%s] stopped", target.getId()) : String.format("Failed to initialize rule chain [%s]!", target.getId());
        msg.getCallback().onFailure(new RuleEngineException(message));
    }
}
