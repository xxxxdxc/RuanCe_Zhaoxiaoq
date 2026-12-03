// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.ruleChain;

import lombok.EqualsAndHashCode;
import lombok.ToString;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ScMsg;

/**
 * Created by ashvayka on 19.03.18.
 */
@EqualsAndHashCode(callSuper = true)
@ToString
final class RuleNodeToSelfMsg extends ScToRuleNodeActorMsg {

    public RuleNodeToSelfMsg(ScContext ctx, ScMsg scMsg) {
        super(ctx, scMsg);
    }

    @Override
    public MsgType getMsgType() {
        return MsgType.RULE_TO_SELF_MSG;
    }

}
