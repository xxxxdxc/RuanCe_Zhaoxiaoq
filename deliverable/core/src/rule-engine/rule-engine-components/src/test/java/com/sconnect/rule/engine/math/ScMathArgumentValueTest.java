// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.math;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;

public class ScMathArgumentValueTest {

    @Test
    public void test_fromMessageBody_then_defaultValue() {
        ScMathArgument scMathArgument = new ScMathArgument(ScMathArgumentType.MESSAGE_BODY, "TestKey");
        scMathArgument.setDefaultValue(5.0);
        ScMathArgumentValue result = ScMathArgumentValue.fromMessageBody(scMathArgument, scMathArgument.getKey(), Optional.ofNullable(JacksonUtil.newObjectNode()));
        Assertions.assertEquals(5.0, result.getValue(), 0d);
    }

    @Test
    public void test_fromMessageBody_then_emptyBody() {
        ScMathArgument scMathArgument = new ScMathArgument(ScMathArgumentType.MESSAGE_BODY, "TestKey");
        Throwable thrown = assertThrows(RuntimeException.class, () -> {
            ScMathArgumentValue result = ScMathArgumentValue.fromMessageBody(scMathArgument, scMathArgument.getKey(), Optional.empty());
        });
        Assertions.assertNotNull(thrown.getMessage());
    }

    @Test
    public void test_fromMessageBody_then_noKey() {
        ScMathArgument scMathArgument = new ScMathArgument(ScMathArgumentType.MESSAGE_BODY, "TestKey");
        Throwable thrown = assertThrows(RuntimeException.class, () -> ScMathArgumentValue.fromMessageBody(scMathArgument, scMathArgument.getKey(), Optional.ofNullable(JacksonUtil.newObjectNode())));
        Assertions.assertNotNull(thrown.getMessage());
    }

    @Test
    public void test_fromMessageBody_then_valueEmpty() {
        ScMathArgument scMathArgument = new ScMathArgument(ScMathArgumentType.MESSAGE_BODY, "TestKey");
        ObjectNode msgData = JacksonUtil.newObjectNode();
        msgData.putNull("TestKey");

        //null value
        Throwable thrown = assertThrows(RuntimeException.class, () -> ScMathArgumentValue.fromMessageBody(scMathArgument, scMathArgument.getKey(), Optional.of(msgData)));
        Assertions.assertNotNull(thrown.getMessage());

        //empty value
        msgData.put("TestKey", "");
        thrown = assertThrows(RuntimeException.class, () -> ScMathArgumentValue.fromMessageBody(scMathArgument, scMathArgument.getKey(), Optional.of(msgData)));
        Assertions.assertNotNull(thrown.getMessage());
    }

    @Test
    public void test_fromMessageBody_then_valueCantConvert_to_double() {
        ScMathArgument scMathArgument = new ScMathArgument(ScMathArgumentType.MESSAGE_BODY, "TestKey");
        ObjectNode msgData = JacksonUtil.newObjectNode();
        msgData.put("TestKey", "Test");

        //string value
        Throwable thrown = assertThrows(RuntimeException.class, () -> ScMathArgumentValue.fromMessageBody(scMathArgument, scMathArgument.getKey(), Optional.of(msgData)));
        Assertions.assertNotNull(thrown.getMessage());

        //object value
        msgData.set("TestKey", JacksonUtil.newObjectNode());
        thrown = assertThrows(RuntimeException.class, () -> ScMathArgumentValue.fromMessageBody(scMathArgument, scMathArgument.getKey(), Optional.of(msgData)));
        Assertions.assertNotNull(thrown.getMessage());
    }

    @Test
    public void test_fromMessageMetadata_then_noKey() {
        ScMathArgument scMathArgument = new ScMathArgument(ScMathArgumentType.MESSAGE_BODY, "TestKey");
        Throwable thrown = assertThrows(RuntimeException.class, () -> ScMathArgumentValue.fromMessageMetadata(scMathArgument, scMathArgument.getKey(), new ScMsgMetaData()));
        Assertions.assertNotNull(thrown.getMessage());
    }

    @Test
    public void test_fromMessageMetadata_then_valueEmpty() {
        ScMathArgument scMathArgument = new ScMathArgument(ScMathArgumentType.MESSAGE_BODY, "TestKey");
        Throwable thrown = assertThrows(RuntimeException.class, () -> ScMathArgumentValue.fromMessageMetadata(scMathArgument, scMathArgument.getKey(), null));
        Assertions.assertNotNull(thrown.getMessage());
    }

    @Test
    public void test_fromString_thenOK() {
        var value = "5.0";
        ScMathArgumentValue result = ScMathArgumentValue.fromString(value);
        Assertions.assertNotNull(result);
        Assertions.assertEquals(5.0, result.getValue(), 0d);
    }

    @Test
    public void test_fromString_then_failure() {
        var value = "Test";
        Throwable thrown = assertThrows(RuntimeException.class, () -> ScMathArgumentValue.fromString(value));
        Assertions.assertNotNull(thrown.getMessage());
    }
}
