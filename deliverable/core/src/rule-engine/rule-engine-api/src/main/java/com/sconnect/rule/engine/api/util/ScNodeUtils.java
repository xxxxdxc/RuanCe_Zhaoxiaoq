// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api.util;

import com.fasterxml.jackson.core.io.JsonStringEncoder;
import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.util.CollectionsUtil;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ScNodeUtils {

    private ScNodeUtils() {
        throw new IllegalStateException("Utility class");
    }

    private static final Pattern DATA_PATTERN = Pattern.compile("(\\$\\[)(.*?)(])");

    private static final String ALL_DATA_TEMPLATE = "$[*]";
    private static final String ALL_METADATA_TEMPLATE = "${*}";

    public static <T> T convert(ScNodeConfiguration configuration, Class<T> clazz) throws ScNodeException {
        try {
            return JacksonUtil.treeToValue(configuration.getData(), clazz);
        } catch (IllegalArgumentException e) {
            throw new ScNodeException(e, true);
        }
    }

    public static List<String> processPatterns(List<String> patterns, ScMsg scMsg) {
        if (CollectionsUtil.isEmpty(patterns)) {
            return Collections.emptyList();
        }
        return patterns.stream().map(p -> processPattern(p, scMsg)).toList();
    }

    public static String processPattern(String pattern, ScMsg scMsg) {
        return processPattern(pattern, scMsg, false);
    }

    public static String processPattern(String pattern, ScMsg scMsg, boolean escapeJsonValues) {
        try {
            String result = processPattern(pattern, scMsg.getMetaData(), escapeJsonValues);
            JsonNode json = JacksonUtil.toJsonNode(scMsg.getData());

            result = result.replace(ALL_DATA_TEMPLATE, JacksonUtil.toString(json));

            if (json.isObject()) {
                Matcher matcher = DATA_PATTERN.matcher(result);
                while (matcher.find()) {
                    String group = matcher.group(2);
                    String[] keys = group.split("\\.");
                    JsonNode jsonNode = json;
                    for (String key : keys) {
                        if (StringUtils.isNotEmpty(key) && jsonNode != null) {
                            jsonNode = jsonNode.get(key);
                        } else {
                            jsonNode = null;
                            break;
                        }
                    }

                    if (jsonNode != null && jsonNode.isValueNode()) {
                        String value = jsonNode.asText();
                        if (escapeJsonValues) {
                            value = escapeJsonValue(value);
                        }
                        result = result.replace(formatDataVarTemplate(group), value);
                    }
                }
            }
            return result;
        } catch (Exception e) {
            throw new RuntimeException("Failed to process pattern!", e);
        }
    }

    private static String processPattern(String pattern, ScMsgMetaData metaData, boolean escapeJsonValues) {
        String replacement = metaData.isEmpty() ? "{}" : JacksonUtil.toString(metaData.getData());
        pattern = pattern.replace(ALL_METADATA_TEMPLATE, replacement);
        return processTemplate(pattern, metaData.values(), escapeJsonValues);
    }

    private static String processPattern(String pattern, ScMsgMetaData metaData) {
        return processPattern(pattern, metaData, false);
    }

    public static String processTemplate(String template, Map<String, String> data) {
        return processTemplate(template, data, false);
    }

    private static String processTemplate(String template, Map<String, String> data, boolean escapeJsonValues) {
        String result = template;
        for (Map.Entry<String, String> kv : data.entrySet()) {
            String value = escapeJsonValues ? escapeJsonValue(kv.getValue()) : kv.getValue();
            result = result.replace(formatMetadataVarTemplate(kv.getKey()), value);
        }
        return result;
    }

    private static String escapeJsonValue(String value) {
        return new String(JsonStringEncoder.getInstance().quoteAsString(value));
    }

    static String formatDataVarTemplate(String key) {
        return "$[" + key + "]";
    }

    static String formatMetadataVarTemplate(String key) {
        return "${" + key + "}";
    }

}
