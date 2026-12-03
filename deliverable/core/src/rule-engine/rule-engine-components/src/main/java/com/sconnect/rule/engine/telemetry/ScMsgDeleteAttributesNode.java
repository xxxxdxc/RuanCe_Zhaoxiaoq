// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.telemetry;

import com.sconnect.rule.engine.api.AttributesDeleteRequest;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.sconnect.server.common.data.DataConstants.NOTIFY_DEVICE_METADATA_KEY;
import static com.sconnect.server.common.data.DataConstants.SCOPE;

@RuleNode(
        type = ComponentType.ACTION,
        name = "delete attributes",
        configClazz = ScMsgDeleteAttributesNodeConfiguration.class,
        nodeDescription = "Delete attributes for Message Originator.",
        nodeDetails = "Attempt to remove attributes by selected keys. If msg originator doesn't have an attribute with " +
                " a key selected in the configuration, it will be ignored. If delete operation is completed successfully, " +
                " rule node will send the \"Attributes Deleted\" event to the root chain of the message originator and " +
                " send the incoming message via <b>Success</b> chain, otherwise, <b>Failure</b> chain is used.",
        configDirective = "scActionNodeDeleteAttributesConfig",
        icon = "remove_circle",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/delete-attributes/"
)
public class ScMsgDeleteAttributesNode implements ScNode {

    private ScMsgDeleteAttributesNodeConfiguration config;
    private List<String> keys;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        config = ScNodeUtils.convert(configuration, ScMsgDeleteAttributesNodeConfiguration.class);
        keys = config.getKeys();
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) throws ExecutionException, InterruptedException, ScNodeException {
        List<String> keysToDelete = keys.stream()
                .map(keyPattern -> ScNodeUtils.processPattern(keyPattern, msg))
                .distinct()
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toList());
        if (keysToDelete.isEmpty()) {
            ctx.tellSuccess(msg);
        } else {
            AttributeScope scope = getScope(msg.getMetaData().getValue(SCOPE));
            ctx.getTelemetryService().deleteAttributes(AttributesDeleteRequest.builder()
                    .tenantId(ctx.getTenantId())
                    .entityId(msg.getOriginator())
                    .scope(scope)
                    .keys(keysToDelete)
                    .notifyDevice(checkNotifyDevice(msg.getMetaData().getValue(NOTIFY_DEVICE_METADATA_KEY), scope))
                    .previousCalculatedFieldIds(msg.getPreviousCalculatedFieldIds())
                    .scMsgId(msg.getId())
                    .scMsgType(msg.getInternalType())
                    .callback(config.isSendAttributesDeletedNotification() ?
                            new AttributesDeleteNodeCallback(ctx, msg, scope.name(), keysToDelete) :
                            new TelemetryNodeCallback(ctx, msg))
                    .build());
        }
    }

    private AttributeScope getScope(String mdScopeValue) {
        if (StringUtils.isNotEmpty(mdScopeValue)) {
            return AttributeScope.valueOf(mdScopeValue);
        }
        return AttributeScope.valueOf(config.getScope());
    }

    private boolean checkNotifyDevice(String notifyDeviceMdValue, AttributeScope scope) {
        return (AttributeScope.SHARED_SCOPE == scope) && (config.isNotifyDevice() || Boolean.parseBoolean(notifyDeviceMdValue));
    }

}
