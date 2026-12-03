// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api.util;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.Map;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

@ExtendWith(MockitoExtension.class)
public class ScNodeUtilsTest {

    private static final String DATA_VARIABLE_TEMPLATE = "$[%s]";
    private static final String METADATA_VARIABLE_TEMPLATE = "${%s}";

    @Test
    public void testSimpleReplacement() {
        String pattern = "ABC ${metadata_key} $[data_key]";
        ScMsgMetaData md = new ScMsgMetaData();
        md.putValue("metadata_key", "metadata_value");

        ObjectNode node = JacksonUtil.newObjectNode();
        node.put("data_key", "data_value");

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(TenantId.SYS_TENANT_ID)
                .copyMetaData(md)
                .data(JacksonUtil.toString(node))
                .build();
        String result = ScNodeUtils.processPattern(pattern, msg);
        Assertions.assertEquals("ABC metadata_value data_value", result);
    }

    @Test
    public void testNoReplacement() {
        String pattern = "ABC ${metadata_key} $[data_key]";
        ScMsgMetaData md = new ScMsgMetaData();
        md.putValue("key", "metadata_value");

        ObjectNode node = JacksonUtil.newObjectNode();
        node.put("key", "data_value");

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(TenantId.SYS_TENANT_ID)
                .copyMetaData(md)
                .data(JacksonUtil.toString(node))
                .build();
        String result = ScNodeUtils.processPattern(pattern, msg);
        Assertions.assertEquals(pattern, result);
    }

    @Test
    public void testSameKeysReplacement() {
        String pattern = "ABC ${key} $[key]";
        ScMsgMetaData md = new ScMsgMetaData();
        md.putValue("key", "metadata_value");

        ObjectNode node = JacksonUtil.newObjectNode();
        node.put("key", "data_value");

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(TenantId.SYS_TENANT_ID)
                .copyMetaData(md)
                .data(JacksonUtil.toString(node))
                .build();
        String result = ScNodeUtils.processPattern(pattern, msg);
        Assertions.assertEquals("ABC metadata_value data_value", result);
    }

    @Test
    public void testComplexObjectReplacement() {
        String pattern = "ABC ${key} $[key1.key2.key3]";
        ScMsgMetaData md = new ScMsgMetaData();
        md.putValue("key", "metadata_value");

        ObjectNode key2Node = JacksonUtil.newObjectNode();
        key2Node.put("key3", "value3");

        ObjectNode key1Node = JacksonUtil.newObjectNode();
        key1Node.set("key2", key2Node);


        ObjectNode node = JacksonUtil.newObjectNode();
        node.set("key1", key1Node);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(TenantId.SYS_TENANT_ID)
                .copyMetaData(md)
                .data(JacksonUtil.toString(node))
                .build();
        String result = ScNodeUtils.processPattern(pattern, msg);
        Assertions.assertEquals("ABC metadata_value value3", result);
    }

    @Test
    public void testArrayReplacementDoesNotWork() {
        String pattern = "ABC ${key} $[key1.key2[0].key3]";
        ScMsgMetaData md = new ScMsgMetaData();
        md.putValue("key", "metadata_value");

        ObjectNode key2Node = JacksonUtil.newObjectNode();
        key2Node.put("key3", "value3");

        ObjectNode key1Node = JacksonUtil.newObjectNode();
        key1Node.set("key2", key2Node);


        ObjectNode node = JacksonUtil.newObjectNode();
        node.set("key1", key1Node);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(TenantId.SYS_TENANT_ID)
                .copyMetaData(md)
                .data(JacksonUtil.toString(node))
                .build();
        String result = ScNodeUtils.processPattern(pattern, msg);
        Assertions.assertEquals("ABC metadata_value $[key1.key2[0].key3]", result);
    }

    @Test
    public void givenKey_whenFormatDataVarTemplate_thenReturnTheSameStringAsFormat() {
        assertThat(ScNodeUtils.formatDataVarTemplate("key"), is("$[key]"));
        assertThat(ScNodeUtils.formatDataVarTemplate("key"), is(String.format(DATA_VARIABLE_TEMPLATE, "key")));

        assertThat(ScNodeUtils.formatDataVarTemplate(""), is("$[]"));
        assertThat(ScNodeUtils.formatDataVarTemplate(""), is(String.format(DATA_VARIABLE_TEMPLATE, "")));

        assertThat(ScNodeUtils.formatDataVarTemplate(null), is("$[null]"));
        assertThat(ScNodeUtils.formatDataVarTemplate(null), is(String.format(DATA_VARIABLE_TEMPLATE, (String) null)));
    }

    @Test
    public void givenKey_whenFormatMetadataVarTemplate_thenReturnTheSameStringAsFormat() {
        assertThat(ScNodeUtils.formatMetadataVarTemplate("key"), is("${key}"));
        assertThat(ScNodeUtils.formatMetadataVarTemplate("key"), is(String.format(METADATA_VARIABLE_TEMPLATE, "key")));

        assertThat(ScNodeUtils.formatMetadataVarTemplate(""), is("${}"));
        assertThat(ScNodeUtils.formatMetadataVarTemplate(""), is(String.format(METADATA_VARIABLE_TEMPLATE, "")));

        assertThat(ScNodeUtils.formatMetadataVarTemplate(null), is("${null}"));
        assertThat(ScNodeUtils.formatMetadataVarTemplate(null), is(String.format(METADATA_VARIABLE_TEMPLATE, (String) null)));
    }

    @Test
    public void testAllMetadataTemplateReplacement() {
        // GIVEN
        String pattern = "META ${*}";
        var metadata = new ScMsgMetaData();
        metadata.putValue("meta_key", "meta_value");

        var msg = ScMsg.newMsg()
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .metaData(metadata)
                .build();

        // WHEN
        String actual = ScNodeUtils.processPattern(pattern, msg);

        // THEN
        String expected = "META {\"meta_key\":\"meta_value\"}";
        assertThat(actual, is(expected));
    }

    @Test
    public void testMultipleAllMetadataTemplatesReplacement() {
        // GIVEN
        String pattern = "${*} then again ${*}";
        var metadata = new ScMsgMetaData();
        metadata.putValue("meta_key", "meta_value");

        var msg = ScMsg.newMsg()
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .metaData(metadata)
                .build();

        // WHEN
        String actual = ScNodeUtils.processPattern(pattern, msg);

        // THEN
        String expected = "{\"meta_key\":\"meta_value\"} then again {\"meta_key\":\"meta_value\"}";
        assertThat(actual, is(expected));
    }

    @Test
    public void testAllDataTemplateReplacement() {
        // GIVEN
        String pattern = "DATA $[*]";
        var dataJson = JacksonUtil.newObjectNode().put("data_key", "data_value");

        var msg = ScMsg.newMsg()
                .data(JacksonUtil.toString(dataJson))
                .metaData(ScMsgMetaData.EMPTY)
                .build();

        // WHEN
        String actual = ScNodeUtils.processPattern(pattern, msg);

        // THEN
        String expected = "DATA {\"data_key\":\"data_value\"}";
        assertThat(actual, is(expected));
    }

    @Test
    public void testMultipleAllDataTemplatesReplacement() {
        // GIVEN
        String pattern = "$[*] then again $[*]";
        var dataJson = JacksonUtil.newObjectNode().put("data_key", "data_value");

        var msg = ScMsg.newMsg()
                .data(JacksonUtil.toString(dataJson))
                .metaData(ScMsgMetaData.EMPTY)
                .build();

        // WHEN
        String actual = ScNodeUtils.processPattern(pattern, msg);

        // THEN
        String expected = "{\"data_key\":\"data_value\"} then again {\"data_key\":\"data_value\"}";
        assertThat(actual, is(expected));
    }

    @Test
    public void testAllDataAndAllMetadataTemplatesSimultaneously() {
        // GIVEN
        String pattern = "META ${*} DATA $[*]";

        var metadata = new ScMsgMetaData(Map.of("meta_key", "meta_value"));
        var dataJson = JacksonUtil.newObjectNode().put("data_key", "data_value");

        var msg = ScMsg.newMsg()
                .data(JacksonUtil.toString(dataJson))
                .metaData(metadata)
                .build();

        // WHEN
        String actual = ScNodeUtils.processPattern(pattern, msg);

        // THEN
        String expected = "META {\"meta_key\":\"meta_value\"} DATA {\"data_key\":\"data_value\"}";
        assertThat(actual, is(expected));
    }

    @Test
    public void testAllDataAndAllMetadataTemplatesSimultaneouslyEmpty() {
        // GIVEN
        String pattern = "META ${*} DATA $[*]";

        var msg = ScMsg.newMsg()
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .metaData(ScMsgMetaData.EMPTY)
                .build();

        // WHEN
        String actual = ScNodeUtils.processPattern(pattern, msg);

        // THEN
        String expected = "META {} DATA {}";
        assertThat(actual, is(expected));
    }

    @Test
    public void testAllDataTemplateArray() {
        // GIVEN
        String pattern = "DATA $[*]";

        var msg = ScMsg.newMsg()
                .data("[1, \"two\", true]")
                .metaData(ScMsgMetaData.EMPTY)
                .build();

        // WHEN
        String actual = ScNodeUtils.processPattern(pattern, msg);

        // THEN
        String expected = "DATA [1,\"two\",true]";
        assertThat(actual, is(expected));
    }

    @Test
    public void testProcessPatternWithJsonEscaping() {
        String pattern = "{\"name\":\"${user}\",\"desc\":\"$[description]\"}";
        ScMsgMetaData md = new ScMsgMetaData();
        md.putValue("user", "John \"Doe\"");

        ObjectNode node = JacksonUtil.newObjectNode();
        node.put("description", "line1\nline2");

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(TenantId.SYS_TENANT_ID)
                .copyMetaData(md)
                .data(JacksonUtil.toString(node))
                .build();

        String result = ScNodeUtils.processPattern(pattern, msg, true);
        Assertions.assertEquals("{\"name\":\"John \\\"Doe\\\"\",\"desc\":\"line1\\nline2\"}", result);

        // Verify the result is valid JSON
        Assertions.assertDoesNotThrow(() -> JacksonUtil.toJsonNode(result));
    }

    @Test
    public void testProcessPatternWithoutJsonEscaping() {
        String pattern = "Hello ${user}, desc: $[description]";
        ScMsgMetaData md = new ScMsgMetaData();
        md.putValue("user", "John \"Doe\"");

        ObjectNode node = JacksonUtil.newObjectNode();
        node.put("description", "line1\nline2");

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(TenantId.SYS_TENANT_ID)
                .copyMetaData(md)
                .data(JacksonUtil.toString(node))
                .build();

        // Without escaping, raw values are substituted as-is
        String result = ScNodeUtils.processPattern(pattern, msg, false);
        Assertions.assertEquals("Hello John \"Doe\", desc: line1\nline2", result);
    }

    @Test
    public void testMixedAllDataMetadataAndNormalTemplates() {
        // GIVEN
        String pattern = "fullMeta=${*}, singleMeta=${meta_key}, fullData=$[*], singleData=$[data_key]";
        var metadata = new ScMsgMetaData(Map.of("meta_key", "meta_value"));
        var dataJson = JacksonUtil.newObjectNode().put("data_key", "data_value");

        var msg = ScMsg.newMsg()
                .data(JacksonUtil.toString(dataJson))
                .metaData(metadata)
                .build();

        // WHEN
        String actual = ScNodeUtils.processPattern(pattern, msg);

        // THEN
        String expected = "fullMeta={\"meta_key\":\"meta_value\"}, singleMeta=meta_value, fullData={\"data_key\":\"data_value\"}, singleData=data_value";
        assertThat(actual, is(expected));
    }

}
