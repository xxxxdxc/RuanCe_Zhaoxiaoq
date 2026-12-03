// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.transform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.util.ScMsgSource;
import com.sconnect.server.common.data.util.ScPair;

public abstract class ScAbstractTransformNodeWithScMsgSource implements ScNode {

    protected static final String FROM_METADATA_PROPERTY = "fromMetadata";

    protected abstract String getNewKeyForUpgradeFromVersionZero();

    protected abstract String getKeyToUpgradeFromVersionOne();

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        ObjectNode configToUpdate = (ObjectNode) oldConfiguration;
        switch (fromVersion) {
            case 0:
                return upgradeToUseScMsgSource(configToUpdate);
            case 1:
                return upgradeNodesWithVersionOneToUseScMsgSource(configToUpdate);
            default:
                return new ScPair<>(false, oldConfiguration);
        }
    }

    private ScPair<Boolean, JsonNode> upgradeToUseScMsgSource(ObjectNode configToUpdate) throws ScNodeException {
        if (!configToUpdate.has(FROM_METADATA_PROPERTY)) {
            throw new ScNodeException("property to update: '" + FROM_METADATA_PROPERTY + "' doesn't exists in configuration!");
        }
        var value = configToUpdate.get(FROM_METADATA_PROPERTY).asText();
        if ("true".equals(value)) {
            configToUpdate.remove(FROM_METADATA_PROPERTY);
            configToUpdate.put(getNewKeyForUpgradeFromVersionZero(), ScMsgSource.METADATA.name());
            return new ScPair<>(true, configToUpdate);
        }
        if ("false".equals(value)) {
            configToUpdate.remove(FROM_METADATA_PROPERTY);
            configToUpdate.put(getNewKeyForUpgradeFromVersionZero(), ScMsgSource.DATA.name());
            return new ScPair<>(true, configToUpdate);
        }
        throw new ScNodeException("property to update: '" + FROM_METADATA_PROPERTY + "' has unexpected value: "
                + value + ". Allowed values: true or false!");
    }

    private ScPair<Boolean, JsonNode> upgradeNodesWithVersionOneToUseScMsgSource(ObjectNode configToUpdate) throws ScNodeException {
        if (configToUpdate.has(getNewKeyForUpgradeFromVersionZero())) {
            return new ScPair<>(false, configToUpdate);
        }
        return upgradeScMsgSourceKey(configToUpdate, getKeyToUpgradeFromVersionOne());
    }

    private ScPair<Boolean, JsonNode> upgradeScMsgSourceKey(ObjectNode configToUpdate, String oldPropertyKey) throws ScNodeException {
        if (!configToUpdate.has(oldPropertyKey)) {
            throw new ScNodeException("property to update: '" + oldPropertyKey + "' doesn't exists in configuration!");
        }
        var value = configToUpdate.get(oldPropertyKey).asText();
        if (ScMsgSource.METADATA.name().equals(value)) {
            configToUpdate.remove(oldPropertyKey);
            configToUpdate.put(getNewKeyForUpgradeFromVersionZero(), ScMsgSource.METADATA.name());
            return new ScPair<>(true, configToUpdate);
        }
        if (ScMsgSource.DATA.name().equals(value)) {
            configToUpdate.remove(oldPropertyKey);
            configToUpdate.put(getNewKeyForUpgradeFromVersionZero(), ScMsgSource.DATA.name());
            return new ScPair<>(true, configToUpdate);
        }
        throw new ScNodeException("property to update: '" + oldPropertyKey + "' has unexpected value: "
                + value + ". Allowed values: true or false!");
    }

}
