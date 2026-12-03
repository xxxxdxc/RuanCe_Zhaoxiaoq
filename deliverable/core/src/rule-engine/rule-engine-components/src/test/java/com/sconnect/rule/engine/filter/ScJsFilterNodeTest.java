// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import com.datastax.oss.driver.api.core.uuid.Uuids;
import com.google.common.util.concurrent.Futures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.ScriptEngine;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.RuleNodeId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.script.ScriptLanguage;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgDataType;
import com.sconnect.server.common.msg.ScMsgMetaData;

import javax.script.ScriptException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ScJsFilterNodeTest {

    private ScJsFilterNode node;

    @Mock
    private ScContext ctx;
    @Mock
    private ScriptEngine scriptEngine;

    private final RuleChainId ruleChainId = new RuleChainId(Uuids.timeBased());
    private final RuleNodeId ruleNodeId = new RuleNodeId(Uuids.timeBased());

    @Test
    public void falseEvaluationDoNotSendMsg() throws ScNodeException {
        initWithScript();
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(null)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .dataType(ScMsgDataType.JSON)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        when(scriptEngine.executeFilterAsync(msg)).thenReturn(Futures.immediateFuture(false));

        node.onMsg(ctx, msg);
        verify(ctx).getDbCallbackExecutor();
        verify(ctx).tellNext(msg, ScNodeConnectionType.FALSE);
    }

    @Test
    public void exceptionInJsThrowsException() throws ScNodeException {
        initWithScript();
        ScMsgMetaData metaData = new ScMsgMetaData();
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(null)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        when(scriptEngine.executeFilterAsync(msg)).thenReturn(Futures.immediateFailedFuture(new ScriptException("error")));


        node.onMsg(ctx, msg);
        verifyError(msg, "error", ScriptException.class);
    }

    @Test
    public void metadataConditionCanBeTrue() throws ScNodeException {
        initWithScript();
        ScMsgMetaData metaData = new ScMsgMetaData();
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(null)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        when(scriptEngine.executeFilterAsync(msg)).thenReturn(Futures.immediateFuture(true));

        node.onMsg(ctx, msg);
        verify(ctx).getDbCallbackExecutor();
        verify(ctx).tellNext(msg, ScNodeConnectionType.TRUE);
    }

    private void initWithScript() throws ScNodeException {
        ScJsFilterNodeConfiguration config = new ScJsFilterNodeConfiguration();
        config.setScriptLang(ScriptLanguage.JS);
        config.setJsScript("scr");
        ScNodeConfiguration nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));

        when(ctx.createScriptEngine(ScriptLanguage.JS, "scr")).thenReturn(scriptEngine);

        node = new ScJsFilterNode();
        node.init(ctx, nodeConfiguration);
    }

    private void verifyError(ScMsg msg, String message, Class expectedClass) {
        ArgumentCaptor<Throwable> captor = ArgumentCaptor.forClass(Throwable.class);
        verify(ctx).tellFailure(same(msg), captor.capture());

        Throwable value = captor.getValue();
        assertEquals(expectedClass, value.getClass());
        assertEquals(message, value.getMessage());
    }
}
