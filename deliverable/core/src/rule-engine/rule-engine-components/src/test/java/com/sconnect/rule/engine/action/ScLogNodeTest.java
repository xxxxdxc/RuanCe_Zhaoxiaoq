// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.action;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.script.ScriptLanguage;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@Slf4j
public class ScLogNodeTest {

    @Test
    void givenMsg_whenToLog_thenReturnString() {
        ScLogNode node = new ScLogNode();
        String data = "{\"key\": \"value\"}";
        ScMsgMetaData metaData = new ScMsgMetaData(Map.of("mdKey1", "mdValue1", "mdKey2", "23"));
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(TenantId.SYS_TENANT_ID)
                .copyMetaData(metaData)
                .data(data)
                .build();

        String logMessage = node.toLogMessage(msg);
        log.info(logMessage);

        assertThat(logMessage).isEqualTo("\n" +
                "Incoming message:\n" +
                "{\"key\": \"value\"}\n" +
                "Incoming metadata:\n" +
                "{\"mdKey1\":\"mdValue1\",\"mdKey2\":\"23\"}");
    }

    @Test
    void givenEmptyDataMsg_whenToLog_thenReturnString() {
        ScLogNode node = new ScLogNode();
        ScMsgMetaData metaData = new ScMsgMetaData(Collections.emptyMap());
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(TenantId.SYS_TENANT_ID)
                .copyMetaData(metaData)
                .data("")
                .build();

        String logMessage = node.toLogMessage(msg);
        log.info(logMessage);

        assertThat(logMessage).isEqualTo("\n" +
                "Incoming message:\n" +
                "\n" +
                "Incoming metadata:\n" +
                "{}");
    }

    @Test
    void givenNullDataMsg_whenToLog_thenReturnString() {
        ScLogNode node = new ScLogNode();
        ScMsgMetaData metaData = new ScMsgMetaData(Collections.emptyMap());
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(TenantId.SYS_TENANT_ID)
                .copyMetaData(metaData)
                .data(null)
                .build();

        String logMessage = node.toLogMessage(msg);
        log.info(logMessage);

        assertThat(logMessage).isEqualTo("\n" +
                "Incoming message:\n" +
                "null\n" +
                "Incoming metadata:\n" +
                "{}");
    }

    @ParameterizedTest
    @EnumSource(ScriptLanguage.class)
    void givenDefaultConfig_whenIsStandardForEachScriptLanguage_thenTrue(ScriptLanguage scriptLanguage) throws ScNodeException {

        ScLogNodeConfiguration config = new ScLogNodeConfiguration().defaultConfiguration();
        config.setScriptLang(scriptLanguage);
        ScLogNode node = spy(new ScLogNode());
        ScNodeConfiguration scNodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));
        ScContext ctx = mock(ScContext.class);
        node.init(ctx, scNodeConfiguration);

        assertThat(node.isStandard(config)).as("Script is standard for language " + scriptLanguage).isTrue();
        verify(node, never()).createScriptEngine(any(), any());
        verify(ctx, never()).createScriptEngine(any(), anyString());

    }

    @Test
    void backwardCompatibility_whenScriptLangIsNull() throws ScNodeException {
        ScLogNodeConfiguration config = new ScLogNodeConfiguration().defaultConfiguration();
        ScLogNode node = spy(new ScLogNode());
        ScNodeConfiguration scNodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));
        ScContext ctx = mock(ScContext.class);
        node.init(ctx, scNodeConfiguration);

        assertThat(node.isStandard(config)).as("Script is standard for language JS").isTrue();
        verify(node, never()).createScriptEngine(any(), any());
        verify(ctx, never()).createScriptEngine(any(), anyString());
    }

    @Test
    void givenScriptEngineEnum_whenNewAdded_thenFailed() {
        assertThat(ScriptLanguage.values().length).as("only two ScriptLanguage supported").isEqualTo(2);
    }

    @Test
    void givenScriptEngineLangJs_whenCreateScriptEngine_thenSupplyJsScript(){
        ScLogNodeConfiguration configJs = new ScLogNodeConfiguration().defaultConfiguration();
        configJs.setScriptLang(ScriptLanguage.JS);
        configJs.setJsScript(configJs.getJsScript() + " // This is JS script " + UUID.randomUUID());
        ScLogNode node = new ScLogNode();
        ScContext ctx = mock(ScContext.class);
        node.createScriptEngine(ctx, configJs);
        verify(ctx).createScriptEngine(ScriptLanguage.JS, configJs.getJsScript());
        verifyNoMoreInteractions(ctx);
    }

    @Test
    void givenScriptEngineLangScExpression_whenCreateScriptEngine_thenSupplyScExpressionScript(){
        ScLogNodeConfiguration configScExpression = new ScLogNodeConfiguration().defaultConfiguration();
        configScExpression.setScriptLang(ScriptLanguage.SC_EXPRESSION);
        configScExpression.setScExpressionScript(configScExpression.getScExpressionScript() + " // This is SC_EXPRESSION script " + UUID.randomUUID());
        ScLogNode node = new ScLogNode();
        ScContext ctx = mock(ScContext.class);
        node.createScriptEngine(ctx, configScExpression);
        verify(ctx).createScriptEngine(ScriptLanguage.SC_EXPRESSION, configScExpression.getScExpressionScript());
        verifyNoMoreInteractions(ctx);
    }

}
