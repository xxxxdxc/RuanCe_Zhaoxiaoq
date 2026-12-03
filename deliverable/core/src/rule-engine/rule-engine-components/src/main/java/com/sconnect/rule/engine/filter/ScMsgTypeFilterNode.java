// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

@RuleNode(
        type = ComponentType.FILTER,
        name = "message type filter",
        configClazz = ScMsgTypeFilterNodeConfiguration.class,
        relationTypes = {ScNodeConnectionType.TRUE, ScNodeConnectionType.FALSE},
        nodeDescription = "Filter incoming messages by Message Type",
        nodeDetails = "If incoming message type is expected - send Message via <b>True</b> chain, otherwise <b>False</b> chain is used.<br><br>" +
                "Output connections: <code>True</code>, <code>False</code>, <code>Failure</code>",
        configDirective = "scFilterNodeMessageTypeConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/filter/message-type-filter/"
)
public class ScMsgTypeFilterNode implements ScNode {

    private ScMsgTypeFilterNodeConfiguration config;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        config = ScNodeUtils.convert(configuration, ScMsgTypeFilterNodeConfiguration.class);
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        ctx.tellNext(msg, config.getMessageTypes().contains(msg.getType()) ? ScNodeConnectionType.TRUE : ScNodeConnectionType.FALSE);
    }

}
