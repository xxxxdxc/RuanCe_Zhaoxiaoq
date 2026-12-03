// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.flow;

import com.sconnect.rule.engine.api.EmptyNodeConfiguration;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

@RuleNode(
        type = ComponentType.FLOW,
        name = "acknowledge",
        configClazz = EmptyNodeConfiguration.class,
        nodeDescription = "Acknowledges the incoming message",
        nodeDetails = "After acknowledgement, the message is pushed to related rule nodes. Useful if you don't care what happens to this message next.",
        configDirective = "scNodeEmptyConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/flow/acknowledge/"
)
public class ScAckNode implements ScNode {

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) {}

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        ctx.ack(msg);
        ctx.tellSuccess(msg);
    }

}
