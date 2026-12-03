// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.queue.PartitionChangeMsg;

import java.util.concurrent.ExecutionException;

/**
 * Created by ashvayka on 19.01.18.
 */
public interface ScNode {

    void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException;

    void onMsg(ScContext ctx, ScMsg msg) throws ExecutionException, InterruptedException, ScNodeException;

    default void destroy() {
    }

    default void onPartitionChangeMsg(ScContext ctx, PartitionChangeMsg msg) {
    }

    /**
     * Upgrades the configuration from a specific version to the current version specified in the
     * {@link RuleNode} annotation for the instance of {@link ScNode}.
     *
     * @param fromVersion        The version from which the configuration needs to be upgraded.
     * @param oldConfiguration   The old configuration to be upgraded.
     * @return                   A pair consisting of a Boolean flag indicating the success of the upgrade
     *                           and a JsonNode representing the upgraded configuration.
     * @throws ScNodeException   If an error occurs during the upgrade process.
     */
    default ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        return new ScPair<>(false, oldConfiguration);
    }

}
