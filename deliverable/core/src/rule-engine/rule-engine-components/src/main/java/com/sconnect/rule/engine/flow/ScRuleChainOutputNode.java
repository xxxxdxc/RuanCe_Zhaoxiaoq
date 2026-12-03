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
        name = "output",
        configClazz = EmptyNodeConfiguration.class,
        nodeDescription = "transfers the message to the caller rule chain",
        nodeDetails = "Produces output of the rule chain processing. " +
                "The output is forwarded to the caller rule chain, as an output of the corresponding \"input\" rule node. " +
                "The output rule node name corresponds to the relation type of the output message, and it is used to forward messages to other rule nodes in the caller rule chain. ",
        configDirective = "scFlowNodeRuleChainOutputConfig",
        outEnabled = false,
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/flow/output/"
)
public class ScRuleChainOutputNode implements ScNode {

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) {}

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        ctx.output(msg, ctx.getSelf().getName());
    }

}
