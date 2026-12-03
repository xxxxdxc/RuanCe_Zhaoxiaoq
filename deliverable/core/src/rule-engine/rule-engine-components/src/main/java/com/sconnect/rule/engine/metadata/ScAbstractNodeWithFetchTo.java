// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.base.Function;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.util.ScMsgSource;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.kv.KvEntry;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.Arrays;
import java.util.NoSuchElementException;

@Slf4j
public abstract class ScAbstractNodeWithFetchTo<C extends ScAbstractFetchToNodeConfiguration> implements ScNode {

    protected final static String FETCH_TO_PROPERTY_NAME = "fetchTo";

    protected C config;
    protected ScMsgSource fetchTo;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        config = loadNodeConfiguration(configuration);
        if (config.getFetchTo() == null) {
            throw new ScNodeException("FetchTo option can't be null! Allowed values: " + Arrays.toString(ScMsgSource.values()));
        }
        fetchTo = config.getFetchTo();
    }

    protected abstract C loadNodeConfiguration(ScNodeConfiguration configuration) throws ScNodeException;

    protected <I extends EntityId> Function<I, I> checkIfEntityIsPresentOrThrow(String message) {
        return id -> {
            if (id == null || id.isNullUid()) {
                throw new NoSuchElementException(message);
            }
            return id;
        };
    }

    protected ObjectNode getMsgDataAsObjectNode(ScMsg msg) {
        var msgDataNode = JacksonUtil.toJsonNode(msg.getData());
        if (msgDataNode == null || !msgDataNode.isObject()) {
            throw new IllegalArgumentException("Message body is not an object!");
        }
        return (ObjectNode) msgDataNode;
    }

    protected void enrichMessage(ObjectNode msgData, ScMsgMetaData metaData, KvEntry kvEntry, String targetKey) {
        if (ScMsgSource.DATA.equals(fetchTo)) {
            JacksonUtil.addKvEntry(msgData, kvEntry, targetKey);
        } else if (ScMsgSource.METADATA.equals(fetchTo)) {
            metaData.putValue(targetKey, kvEntry.getValueAsString());
        }
    }

    protected ScMsg transformMessage(ScMsg msg, ObjectNode msgDataNode, ScMsgMetaData msgMetaData) {
        switch (fetchTo) {
            case DATA:
                return msg.transform()
                        .data(JacksonUtil.toString(msgDataNode))
                        .build();
            case METADATA:
                return msg.transform()
                        .metaData(msgMetaData)
                        .build();
            default:
                log.debug("Unexpected FetchTo value: {}. Allowed values: {}", fetchTo, ScMsgSource.values());
                return msg;
        }
    }

    protected ScPair<Boolean, JsonNode> upgradeRuleNodesWithOldPropertyToUseFetchTo(
            JsonNode oldConfiguration,
            String oldProperty,
            String ifTrue,
            String ifFalse
    ) throws ScNodeException {
        var newConfig = (ObjectNode) oldConfiguration;
        if (!newConfig.has(oldProperty)) {
            throw new ScNodeException("property to update: '" + oldProperty + "' doesn't exists in configuration!");
        }
        return upgradeConfigurationToUseFetchTo(oldProperty, ifTrue, ifFalse, newConfig);
    }

    protected ScPair<Boolean, JsonNode> upgradeConfigurationToUseFetchTo(
            String oldProperty, String ifTrue,
            String ifFalse, ObjectNode newConfig
    ) throws ScNodeException {
        var value = newConfig.get(oldProperty).asText();
        if ("true".equals(value)) {
            newConfig.remove(oldProperty);
            newConfig.put(FETCH_TO_PROPERTY_NAME, ifTrue);
            return new ScPair<>(true, newConfig);
        } else if ("false".equals(value)) {
            newConfig.remove(oldProperty);
            newConfig.put(FETCH_TO_PROPERTY_NAME, ifFalse);
            return new ScPair<>(true, newConfig);
        } else {
            throw new ScNodeException("property to update: '" + oldProperty + "' has unexpected value: "
                    + value + ". Allowed values: true or false!");
        }
    }

}
