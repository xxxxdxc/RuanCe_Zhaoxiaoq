// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.mail;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScEmail;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

public class ScMsgToEmailNodeTest {

    private static final int EXPECTED_TEMPERATURE = 30;
    private static final String EXPECTED_DEVICE_NAME = "TH-001";
    private static final String EXPECTED_DEVICE_TYPE = "thermostat";
    private static final String EXPECTED_SUBJECT = "Device " + EXPECTED_DEVICE_TYPE + " temperature high";
    private static final String EXPECTED_BODY = "Device " + EXPECTED_DEVICE_NAME + " has high temperature " + EXPECTED_TEMPERATURE;
    private static final String EXPECTED_TO_EMAIL = "user@email.io";
    private static final String DYNAMIC_MAIL_BODY_TYPE = "dynamic";

    private EntityId originator;
    private ScMsgToEmailNode node;
    private ScMsgToEmailNodeConfiguration config;

    private ScContext ctxMock;

    @BeforeEach
    void setUp() throws ScNodeException {
        ctxMock = mock(ScContext.class);
        originator = new DeviceId(UUID.randomUUID());
        config = new ScMsgToEmailNodeConfiguration().defaultConfiguration();
        node = new ScMsgToEmailNode();
        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
    }

    @AfterEach
    void tearDown() {
        node.destroy();
    }

    @Test
    void givenDefaultConfig_whenVerify_thenOK() {
        // GIVEN-WHEN-THEN
        assertThat(config.getFromTemplate()).isEqualTo("info@testmail.org");
        assertThat(config.getToTemplate()).isEqualTo("${userEmail}");
        assertThat(config.getSubjectTemplate()).isEqualTo("Device ${deviceType} temperature high");
        assertThat(config.getBodyTemplate()).isEqualTo("Device ${deviceName} has high temperature $[temperature]");
    }

    @ParameterizedTest
    @MethodSource("MailBodyTypeTestConfig")
    public void givenMailBodyTypeTestConfig_whenOnMsg_thenVerify(MailBodyTypeTestConfig testConfig) throws ScNodeException {
        // GIVEN
        String mailBodyType = testConfig.getMailBodyType();
        config.setMailBodyType(mailBodyType);
        if (DYNAMIC_MAIL_BODY_TYPE.equals(mailBodyType)) {
            config.setIsHtmlTemplate("${html}");
        }
        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));

        var md = new ScMsgMetaData();
        md.putValue("userEmail", EXPECTED_TO_EMAIL);
        md.putValue("deviceType", EXPECTED_DEVICE_TYPE);
        md.putValue("deviceName", EXPECTED_DEVICE_NAME);
        if (testConfig.getIsHtmlTemplateMdValue() != null) {
            md.putValue("html", testConfig.getIsHtmlTemplateMdValue());
        }

        var msgDataStr = "{\"temperature\": " + EXPECTED_TEMPERATURE + "}";
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(md)
                .data(msgDataStr)
                .build();

        // WHEN
        node.onMsg(ctxMock, msg);

        // THEN
        var msgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        var typeCaptor = ArgumentCaptor.forClass(ScMsgType.class);
        var originatorCaptor = ArgumentCaptor.forClass(EntityId.class);
        var metadataCaptor = ArgumentCaptor.forClass(ScMsgMetaData.class);
        var dataCaptor = ArgumentCaptor.forClass(String.class);
        verify(ctxMock).transformMsg(
                msgCaptor.capture(),
                typeCaptor.capture(),
                originatorCaptor.capture(),
                metadataCaptor.capture(),
                dataCaptor.capture()
        );
        verify(ctxMock, never()).tellFailure(any(), any());

        Assertions.assertEquals(ScMsgType.SEND_EMAIL, typeCaptor.getValue());
        Assertions.assertEquals(originator, originatorCaptor.getValue());
        Assertions.assertNotSame(md, metadataCaptor.getValue());

        var actual = JacksonUtil.fromBytes(dataCaptor.getValue().getBytes(), ScEmail.class);
        var expected = getExpectedScEmail(testConfig.isExpectedHtmlValue());

        Assertions.assertEquals(expected, actual);
    }

    private ScEmail getExpectedScEmail(boolean html) {
        return ScEmail.builder()
                .from(config.getFromTemplate())
                .to(EXPECTED_TO_EMAIL)
                .subject(EXPECTED_SUBJECT)
                .body(EXPECTED_BODY)
                .html(html)
                .build();
    }

    static Stream<MailBodyTypeTestConfig> MailBodyTypeTestConfig() {
        return Stream.of(
                new MailBodyTypeTestConfig(false, "false", null),
                new MailBodyTypeTestConfig(false, null, null),
                new MailBodyTypeTestConfig(false, DYNAMIC_MAIL_BODY_TYPE, "false"),
                new MailBodyTypeTestConfig(true, DYNAMIC_MAIL_BODY_TYPE, "true"),
                new MailBodyTypeTestConfig(true, "true", null)
        );
    }

    @Data
    @RequiredArgsConstructor
    static class MailBodyTypeTestConfig {
        private final boolean expectedHtmlValue;
        private final String mailBodyType;
        private final String isHtmlTemplateMdValue;
    }

}
