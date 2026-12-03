// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.transform;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScriptEngine;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.script.ScriptLanguage;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;

@RuleNode(
        type = ComponentType.TRANSFORMATION,
        name = "script",
        configClazz = ScTransformMsgNodeConfiguration.class,
        nodeDescription = "Change Message payload, Metadata or Message type using JavaScript",
        nodeDetails = "JavaScript function receive 3 input parameters <br/> " +
                "<code>msg</code> - is a message payload.<br/>" +
                "<code>metadata</code> - is a message metadata.<br/>" +
                "<code>msgType</code> - is a message type.<br/>" +
                "Should return the following structure:<br/>" +
                "<code>{ msg: <i style=\"color: #666;\">new payload</i>,<br/>&nbsp&nbsp&nbspmetadata: <i style=\"color: #666;\">new metadata</i>,<br/>&nbsp&nbsp&nbspmsgType: <i style=\"color: #666;\">new msgType</i> }</code><br/>" +
                "All fields in resulting object are optional and will be taken from original message if not specified.<br><br>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        configDirective = "scTransformationNodeScriptConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/transformation/script/"
)
public class ScTransformMsgNode extends ScAbstractTransformNode<ScTransformMsgNodeConfiguration> {

    private ScriptEngine scriptEngine;

    @Override
    protected ScTransformMsgNodeConfiguration loadNodeConfiguration(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        var config = ScNodeUtils.convert(configuration, ScTransformMsgNodeConfiguration.class);
        scriptEngine = ctx.createScriptEngine(config.getScriptLang(),
                ScriptLanguage.SC_EXPRESSION.equals(config.getScriptLang()) ? config.getScExpressionScript() : config.getJsScript());
        return config;
    }

    @Override
    protected ListenableFuture<List<ScMsg>> transform(ScContext ctx, ScMsg msg) {
        return scriptEngine.executeUpdateAsync(msg);
    }

    @Override
    protected void transformFailure(ScContext ctx, ScMsg msg, Throwable t) {
        super.transformFailure(ctx, msg, t);
    }

    @Override
    public void destroy() {
        if (scriptEngine != null) {
            scriptEngine.destroy();
        }
    }

}
