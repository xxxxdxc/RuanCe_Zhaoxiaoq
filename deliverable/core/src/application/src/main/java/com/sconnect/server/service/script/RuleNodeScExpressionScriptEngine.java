// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.script;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.script.api.RuleNodeScriptFactory;
import com.sconnect.script.api.ScScriptException;
import com.sconnect.script.api.ScriptType;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.KvEntry;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.google.common.util.concurrent.MoreExecutors.directExecutor;

public class RuleNodeScExpressionScriptEngine extends RuleNodeScriptEngine<ScExpressionInvokeService, Object> {

    public RuleNodeScExpressionScriptEngine(TenantId tenantId, ScExpressionInvokeService scriptInvokeService, String script, String... argNames) {
        this(tenantId, scriptInvokeService, ScriptType.RULE_NODE_SCRIPT, script, argNames);
    }

    public RuleNodeScExpressionScriptEngine(TenantId tenantId, ScExpressionInvokeService scriptInvokeService, ScriptType scriptType, String script, String... argNames) {
        super(tenantId, scriptInvokeService, scriptType, script, argNames);
    }

    @Override
    protected Object[] prepareArgs(ScMsg msg) {
        Object[] args = new Object[3];
        if (msg.getData() != null) {
            args[0] = JacksonUtil.fromString(msg.getData(), Object.class);
        } else {
            args[0] = new HashMap<>();
        }
        args[1] = new HashMap<>(msg.getMetaData().getData());
        args[2] = msg.getType();
        return args;
    }

    @Override
    protected Object prepareAttributes(Map<String, KvEntry> attributes) {
        var result = new HashMap<>();
        if (attributes != null) {
            attributes.forEach((k, v) -> {
                switch (v.getDataType()) {
                    case STRING:
                        v.getStrValue().ifPresent(val -> result.put(k, val));
                        break;
                    case BOOLEAN:
                        v.getBooleanValue().ifPresent(val -> result.put(k, val));
                        break;
                    case DOUBLE:
                        v.getDoubleValue().ifPresent(val -> result.put(k, val));
                        break;
                    case LONG:
                        v.getLongValue().ifPresent(val -> result.put(k, val));
                        break;
                    case JSON:
                        v.getJsonValue().ifPresent(val -> result.put(k, JacksonUtil.toJsonNode(val)));
                        break;
                }
            });
        }
        return result;
    }

    @Override
    protected List<ScMsg> executeUpdateTransform(ScMsg msg, Object result) {
        if (result instanceof Map msgData) {
            return Collections.singletonList(unbindMsg(msgData, msg));
        } else if (result instanceof Collection resultCollection) {
            List<ScMsg> res = new ArrayList<>(resultCollection.size());
            for (Object resObject : resultCollection) {
                if (resObject instanceof Map msgData) {
                    res.add(unbindMsg(msgData, msg));
                } else {
                    throw wrongResultType(resObject);
                }
            }
            return res;
        }
        throw wrongResultType(result);
    }

    @Override
    protected ScMsg executeGenerateTransform(ScMsg prevMsg, Object result) {
        if (result instanceof Map msgData) {
            return unbindMsg(msgData, prevMsg);
        }
        throw wrongResultType(result);
    }

    @Override
    protected boolean executeFilterTransform(Object result) {
        if (result instanceof Boolean b) {
            return b;
        }
        throw wrongResultType(result);
    }

    @Override
    protected Set<String> executeSwitchTransform(Object result) {
        if (result instanceof String str) {
            return Collections.singleton(str);
        }
        if (result instanceof Collection<?> resultCollection) {
            Set<String> res = new HashSet<>(resultCollection.size());
            for (Object resObject : resultCollection) {
                if (resObject instanceof String str) {
                    res.add(str);
                } else {
                    throw wrongResultType(resObject);
                }
            }
            return res;
        }
        throw wrongResultType(result);
    }

    @Override
    public ListenableFuture<JsonNode> executeJsonAsync(ScMsg msg) {
        return Futures.transform(executeScriptAsync(msg), JacksonUtil::valueToTree, directExecutor());
    }

    @Override
    protected Object convertResult(Object result) {
        return result;
    }

    @Override
    protected String executeToStringTransform(Object result) {
        return result instanceof String str ? str : JacksonUtil.toString(result);
    }

    private static ScMsg unbindMsg(Map msgData, ScMsg msg) {
        String data = null;
        Map<String, String> metadata = null;
        String messageType = null;
        if (msgData.containsKey(RuleNodeScriptFactory.MSG)) {
            data = JacksonUtil.toString(msgData.get(RuleNodeScriptFactory.MSG));
        }
        if (msgData.containsKey(RuleNodeScriptFactory.METADATA)) {
            Object msgMetadataObj = msgData.get(RuleNodeScriptFactory.METADATA);
            if (msgMetadataObj instanceof Map<?, ?> msgMetadataObjAsMap) {
                metadata = msgMetadataObjAsMap.entrySet().stream()
                        .filter(e -> e.getValue() != null)
                        .collect(Collectors.toMap(e -> e.getKey().toString(), e -> e.getValue().toString()));
            } else {
                metadata = JacksonUtil.convertValue(msgMetadataObj, new TypeReference<>() {});
            }
        }
        if (msgData.containsKey(RuleNodeScriptFactory.MSG_TYPE)) {
            messageType = msgData.get(RuleNodeScriptFactory.MSG_TYPE).toString();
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

    private ScScriptException wrongResultType(Object result) {
        String className = toClassName(result);
        return new ScScriptException(scriptId, ScScriptException.ErrorCode.RUNTIME, null, new ClassCastException("Wrong result type: " + className));
    }

    private static String toClassName(Object result) {
        return result != null ? result.getClass().getSimpleName() : "null";
    }

}
