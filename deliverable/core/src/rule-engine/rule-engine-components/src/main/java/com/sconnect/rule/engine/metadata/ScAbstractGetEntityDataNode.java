// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.metadata;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.util.ScMsgSource;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;

import static com.sconnect.common.util.DonAsynchron.withCallback;

@Slf4j
public abstract class ScAbstractGetEntityDataNode<T extends EntityId> extends ScAbstractGetMappedDataNode<T, ScGetEntityDataNodeConfiguration> {

    private final static String DATA_TO_FETCH_PROPERTY_NAME = "dataToFetch";
    private static final String OLD_DATA_TO_FETCH_PROPERTY_NAME = "telemetry";
    private final static String DATA_MAPPING_PROPERTY_NAME = "dataMapping";
    private static final String OLD_DATA_MAPPING_PROPERTY_NAME = "attrMapping";

    private static final String DATA_TO_FETCH_VALIDATION_MSG = "DataToFetch property has invalid value: %s." +
            " Only ATTRIBUTES and LATEST_TELEMETRY values supported!";

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        var msgDataAsObjectNode = ScMsgSource.DATA.equals(fetchTo) ? getMsgDataAsObjectNode(msg) : null;
        withCallback(findEntityAsync(ctx, msg.getOriginator()),
                entityId -> processDataAndTell(ctx, msg, entityId, msgDataAsObjectNode),
                t -> ctx.tellFailure(msg, t), ctx.getDbCallbackExecutor());
    }

    protected abstract ListenableFuture<T> findEntityAsync(ScContext ctx, EntityId originator);

    protected void checkDataToFetchSupportedOrElseThrow(DataToFetch dataToFetch) throws ScNodeException {
        if (dataToFetch == null || dataToFetch.equals(DataToFetch.FIELDS)) {
            throw new ScNodeException(String.format(DATA_TO_FETCH_VALIDATION_MSG, dataToFetch));
        }
    }

    protected void processDataAndTell(ScContext ctx, ScMsg msg, T entityId, ObjectNode msgDataAsJsonNode) {
        DataToFetch dataToFetch = config.getDataToFetch();
        switch (dataToFetch) {
            case ATTRIBUTES -> processAttributesKvEntryData(ctx, msg, entityId, msgDataAsJsonNode);
            case LATEST_TELEMETRY -> processTsKvEntryData(ctx, msg, entityId, msgDataAsJsonNode);
            case FIELDS -> processFieldsData(ctx, msg, entityId, msgDataAsJsonNode, true);
        }
    }

    protected ScPair<Boolean, JsonNode> upgradeToUseFetchToAndDataToFetch(JsonNode oldConfiguration) throws ScNodeException {
        return new ScPair<>(true, upgradeConfigToUseFetchToAndDataToFetch((ObjectNode) oldConfiguration));
    }

    protected ObjectNode upgradeConfigToUseFetchToAndDataToFetch(ObjectNode oldConfiguration) throws ScNodeException {
        if (!oldConfiguration.has(OLD_DATA_TO_FETCH_PROPERTY_NAME)) {
            throw new ScNodeException("property to update: '" + OLD_DATA_TO_FETCH_PROPERTY_NAME + "' doesn't exists in configuration!");
        }
        if (!oldConfiguration.has(OLD_DATA_MAPPING_PROPERTY_NAME)) {
            throw new ScNodeException("property to update: '" + OLD_DATA_MAPPING_PROPERTY_NAME + "' doesn't exists in configuration!");
        }
        oldConfiguration.set(DATA_MAPPING_PROPERTY_NAME, oldConfiguration.get(OLD_DATA_MAPPING_PROPERTY_NAME));
        oldConfiguration.remove(OLD_DATA_MAPPING_PROPERTY_NAME);
        var value = oldConfiguration.get(OLD_DATA_TO_FETCH_PROPERTY_NAME).asText();
        if ("true".equals(value)) {
            oldConfiguration.remove(OLD_DATA_TO_FETCH_PROPERTY_NAME);
            oldConfiguration.put(DATA_TO_FETCH_PROPERTY_NAME, DataToFetch.LATEST_TELEMETRY.name());
        } else if ("false".equals(value)) {
            oldConfiguration.remove(OLD_DATA_TO_FETCH_PROPERTY_NAME);
            oldConfiguration.put(DATA_TO_FETCH_PROPERTY_NAME, DataToFetch.ATTRIBUTES.name());
        } else {
            throw new ScNodeException("property to update: '" + OLD_DATA_TO_FETCH_PROPERTY_NAME + "' has unexpected value: " + value + ". Allowed values: true or false!");
        }
        oldConfiguration.put(FETCH_TO_PROPERTY_NAME, ScMsgSource.METADATA.name());
        return oldConfiguration;
    }

}
