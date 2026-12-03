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
import com.sconnect.rule.engine.util.EntitiesRelatedDeviceIdAsyncLoader;
import com.sconnect.rule.engine.util.ScMsgSource;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;

@RuleNode(
        type = ComponentType.ENRICHMENT,
        name = "related device attributes",
        configClazz = ScGetDeviceAttrNodeConfiguration.class,
        version = 1,
        nodeDescription = "Add originators related device attributes and/or latest telemetry values into message or message metadata",
        nodeDetails = "Related device lookup based on the configured relation query. " +
                "If multiple related devices are found, only first device is used for message enrichment, other entities are discarded. " +
                "Useful when you need to retrieve attributes and/or latest telemetry values from device that has a relation " +
                "to the message originator and use them for further message processing.<br><br>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        configDirective = "scEnrichmentNodeDeviceAttributesConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/enrichment/related-device-attributes/"
)
public class ScGetDeviceAttrNode extends ScAbstractGetAttributesNode<ScGetDeviceAttrNodeConfiguration, DeviceId> {

    private static final String RELATED_DEVICE_NOT_FOUND_MESSAGE = "Failed to find related device to message originator using relation query specified in the configuration!";

    @Override
    protected ScGetDeviceAttrNodeConfiguration loadNodeConfiguration(ScNodeConfiguration configuration) throws ScNodeException {
        return ScNodeUtils.convert(configuration, ScGetDeviceAttrNodeConfiguration.class);
    }

    @Override
    protected ListenableFuture<DeviceId> findEntityIdAsync(ScContext ctx, ScMsg msg) {
        return Futures.transform(
                EntitiesRelatedDeviceIdAsyncLoader.findDeviceAsync(ctx, msg.getOriginator(), config.getDeviceRelationsQuery()),
                checkIfEntityIsPresentOrThrow(RELATED_DEVICE_NOT_FOUND_MESSAGE),
                ctx.getDbCallbackExecutor());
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
