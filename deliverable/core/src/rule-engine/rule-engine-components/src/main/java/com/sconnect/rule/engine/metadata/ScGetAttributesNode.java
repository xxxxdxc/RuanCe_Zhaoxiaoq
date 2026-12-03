// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.util.ScMsgSource;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;

@RuleNode(
        type = ComponentType.ENRICHMENT,
        name = "originator attributes",
        configClazz = ScGetAttributesNodeConfiguration.class,
        version = 1,
        nodeDescription = "Adds attributes and/or latest timeseries data for the message originator to the message or message metadata",
        nodeDetails = "Useful when you need to retrieve some attributes or the latest telemetry readings from the message originator " +
                "that are not included in the incoming message to use them for further message processing. " +
                "For example to filter messages based on the threshold value stored in the attributes.<br><br>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        configDirective = "scEnrichmentNodeOriginatorAttributesConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/enrichment/originator-attributes/"
)
public class ScGetAttributesNode extends ScAbstractGetAttributesNode<ScGetAttributesNodeConfiguration, EntityId> {

    @Override
    protected ScGetAttributesNodeConfiguration loadNodeConfiguration(ScNodeConfiguration configuration) throws ScNodeException {
        return ScNodeUtils.convert(configuration, ScGetAttributesNodeConfiguration.class);
    }

    @Override
    protected ListenableFuture<EntityId> findEntityIdAsync(ScContext ctx, ScMsg msg) {
        return Futures.immediateFuture(msg.getOriginator());
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        return fromVersion == 0 ?
                upgradeRuleNodesWithOldPropertyToUseFetchTo(
                        oldConfiguration,
                        "fetchToData",
                        ScMsgSource.DATA.name(),
                        ScMsgSource.METADATA.name()) :
                new ScPair<>(false, oldConfiguration);
    }

}
