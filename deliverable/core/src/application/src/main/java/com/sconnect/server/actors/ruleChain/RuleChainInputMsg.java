// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.ruleChain;

import lombok.EqualsAndHashCode;
import lombok.ToString;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ScMsg;

/**
 * Created by ashvayka on 19.03.18.
 */
@EqualsAndHashCode(callSuper = true)
@ToString
public final class RuleChainInputMsg extends ScToRuleChainActorMsg {

    public RuleChainInputMsg(RuleChainId target, ScMsg scMsg) {
        super(scMsg, target);
    }

    @Override
    public MsgType getMsgType() {
        return MsgType.RULE_CHAIN_INPUT_MSG;
    }
}
