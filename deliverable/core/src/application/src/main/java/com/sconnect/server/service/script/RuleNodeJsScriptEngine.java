// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.script;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.google.common.collect.Maps;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.common.util.JacksonUtil;import com.sconnect.script.api.RuleNodeScriptFactory;
import com.sconnect.script.api.ScriptType;
import com.sconnect.script.api.ScScriptException;
import com.sconnect.script.api.js.JsInvokeService;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.KvEntry;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RuleNodeJsScriptEngine extends RuleNodeScriptEngine<JsInvokeService, JsonNode> {

    public RuleNodeJsScriptEngine(TenantId tenantId, JsInvokeService scriptInvokeService, String script, String... argNames) {
        this(tenantId, scriptInvokeService, ScriptType.RULE_NODE_SCRIPT, script, argNames);
    }

    public RuleNodeJsScriptEngine(TenantId tenantId, JsInvokeService scriptInvokeService, ScriptType scriptType, String script, String... argNames) {
        super(tenantId, scriptInvokeService, scriptType, script, argNames);
    }

    @Override
    protected Object[] prepareArgs(ScMsg msg) {
        String[] args = new String[3];
        if (msg.getData() != null) {
            args[0] = msg.getData();
        } else {
            args[0] = "";
        }
        args[1] = JacksonUtil.toString(msg.getMetaData().getData());
        args[2] = msg.getType();
        return args;
    }

    @Override
    protected Object prepareAttributes(Map<String, KvEntry> attributes) {
        return JacksonUtil.toString(Maps.transformValues(attributes, KvEntry::getValueAsString));
    }

    @Override
    protected List<ScMsg> executeUpdateTransform(ScMsg msg, JsonNode json) {
        if (json.isObject()) {
            return Collections.singletonList(unbindMsg(json, msg));
        } else if (json.isArray()) {
            List<ScMsg> res = new ArrayList<>(json.size());
            json.forEach(jsonObject -> res.add(unbindMsg(jsonObject, msg)));
            return res;
        }
        throw wrongResultType(json);
    }

    @Override
    protected ScMsg executeGenerateTransform(ScMsg prevMsg, JsonNode result) {
        if (!result.isObject()) {
            throw wrongResultType(result);
        }
        return unbindMsg(result, prevMsg);
    }

    @Override
    protected boolean executeFilterTransform(JsonNode json) {
        if (json.isBoolean()) {
            return json.asBoolean();
        }
        throw wrongResultType(json);
    }

    @Override
    protected Set<String> executeSwitchTransform(JsonNode result) {
        if (result.isTextual()) {
            return Collections.singleton(result.asText());
        }
        if (result.isArray()) {
            Set<String> nextStates = new HashSet<>();
            for (JsonNode val : result) {
                if (!val.isTextual()) {
                    throw wrongResultType(val);
                } else {
                    nextStates.add(val.asText());
                }
            }
            return nextStates;
        }
        throw wrongResultType(result);
    }

    @Override
    public ListenableFuture<JsonNode> executeJsonAsync(ScMsg msg) {
        return executeScriptAsync(msg);
    }

    @Override
    protected String executeToStringTransform(JsonNode result) {
        if (result.isTextual()) {
            return result.asText();
        }
        throw wrongResultType(result);
    }

    @Override
    protected JsonNode convertResult(Object result) {
        if (result == null) {
            return NullNode.getInstance();
        }
        if (result instanceof String text) {
            return JacksonUtil.toJsonNode(text);
        }
        /*
         * A script node returns an object, and the local engine hands it over as a
         * Nashorn ScriptObjectMirror. Calling toString() on that yields
         * "[object Object]", which used to make every script node fail to parse its
         * own result. Serialising through Jackson keeps the documented contract
         * ({msg, metadata, msgType}) working on both engines.
         */
        return JacksonUtil.toJsonNode(JacksonUtil.toString(result));
    }

    private static ScMsg unbindMsg(JsonNode msgData, ScMsg msg) {
        String data = null;
        Map<String, String> metadata = null;
        String messageType = null;
        if (msgData.has(RuleNodeScriptFactory.MSG)) {
            JsonNode msgPayload = msgData.get(RuleNodeScriptFactory.MSG);
            data = JacksonUtil.toString(msgPayload);
        }
        if (msgData.has(RuleNodeScriptFactory.METADATA)) {
            JsonNode msgMetadata = msgData.get(RuleNodeScriptFactory.METADATA);
            metadata = JacksonUtil.convertValue(msgMetadata, new TypeReference<>() {});
        }
        if (msgData.has(RuleNodeScriptFactory.MSG_TYPE)) {
            messageType = msgData.get(RuleNodeScriptFactory.MSG_TYPE).asText();
        }
        String newData = data != null ? data : msg.getData();
        ScMsgMetaData newMetadata = metadata != null ? new ScMsgMetaData(metadata) : msg.getMetaData().copy();
        String newMessageType = StringUtils.isNotEmpty(messageType) ? messageType : msg.getType();
        return msg.transform()
                .type(newMessageType)
                .metaData(newMetadata)
                .data(newData)
                .build();
    }

    private ScScriptException wrongResultType(JsonNode result) {
        return new ScScriptException(scriptId, ScScriptException.ErrorCode.RUNTIME, null, new ClassCastException("Wrong result type: " + result.getNodeType()));
    }

}
