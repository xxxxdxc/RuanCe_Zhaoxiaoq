// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.util.ScMsgSource;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.security.DeviceCredentialsType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;

import java.util.concurrent.ExecutionException;

@RuleNode(
        type = ComponentType.ENRICHMENT,
        name = "fetch device credentials",
        version = 1,
        configClazz = ScFetchDeviceCredentialsNodeConfiguration.class,
        nodeDescription = "Adds device credentials to the message or message metadata",
        nodeDetails = "if message originator type is Device and device credentials was successfully fetched, " +
                "rule node enriches message or message metadata with <i>credentialsType</i> and <i>credentials</i> properties. " +
                "Useful when you need to fetch device credentials and use them for further message processing. " +
                "For example, use device credentials to interact with external systems.<br><br>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        configDirective = "scEnrichmentNodeFetchDeviceCredentialsConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/enrichment/fetch-device-credentials/"
)
public class ScFetchDeviceCredentialsNode extends ScAbstractNodeWithFetchTo<ScFetchDeviceCredentialsNodeConfiguration> {

    private static final String CREDENTIALS = "credentials";
    private static final String CREDENTIALS_TYPE = "credentialsType";

    @Override
    protected ScFetchDeviceCredentialsNodeConfiguration loadNodeConfiguration(ScNodeConfiguration configuration) throws ScNodeException {
        return ScNodeUtils.convert(configuration, ScFetchDeviceCredentialsNodeConfiguration.class);
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) throws ExecutionException, InterruptedException, ScNodeException {
        var originator = msg.getOriginator();
        var msgDataAsObjectNode = ScMsgSource.DATA.equals(fetchTo) ? getMsgDataAsObjectNode(msg) : null;
        if (!EntityType.DEVICE.equals(originator.getEntityType())) {
            ctx.tellFailure(msg, new RuntimeException("Unsupported originator type: " + originator.getEntityType() + "!"));
            return;
        }

        var deviceId = new DeviceId(msg.getOriginator().getId());
        var deviceCredentials = ctx.getDeviceCredentialsService().findDeviceCredentialsByDeviceId(ctx.getTenantId(), deviceId);
        if (deviceCredentials == null) {
            ctx.tellFailure(msg, new RuntimeException("Failed to get Device Credentials for device: " + deviceId + "!"));
            return;
        }
        var credentialsType = deviceCredentials.getCredentialsType();
        var credentialsInfo = ctx.getDeviceCredentialsService().toCredentialsInfo(deviceCredentials);
        var metaData = msg.getMetaData().copy();
        if (ScMsgSource.METADATA.equals(fetchTo)) {
            metaData.putValue(CREDENTIALS_TYPE, credentialsType.name());
            if (credentialsType.equals(DeviceCredentialsType.ACCESS_TOKEN) || credentialsType.equals(DeviceCredentialsType.X509_CERTIFICATE)) {
                metaData.putValue(CREDENTIALS, credentialsInfo.asText());
            } else {
                metaData.putValue(CREDENTIALS, JacksonUtil.toString(credentialsInfo));
            }
        } else if (ScMsgSource.DATA.equals(fetchTo)) {
            msgDataAsObjectNode.put(CREDENTIALS_TYPE, credentialsType.name());
            msgDataAsObjectNode.set(CREDENTIALS, credentialsInfo);
        }
        ScMsg transformedMsg = transformMessage(msg, msgDataAsObjectNode, metaData);
        ctx.tellSuccess(transformedMsg);
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        return fromVersion == 0 ?
                upgradeRuleNodesWithOldPropertyToUseFetchTo(
                        oldConfiguration,
                        "fetchToMetadata",
                        ScMsgSource.METADATA.name(),
                        ScMsgSource.DATA.name()) :
                new ScPair<>(false, oldConfiguration);
    }

}
