// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.integration;

import com.google.common.util.concurrent.FutureCallback;
import jakarta.annotation.Nullable;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

@RuleNode(
        type = ComponentType.ACTION,
        name = "integration downlink",
        configClazz = ScIntegrationDownlinkConfiguration.class,
        nodeDescription = "Pushes downlink message to selected integration",
        nodeDetails = "Will push downlink message to the selected integration queue.",
        configDirective = "scActionNodeIntegrationDownlinkConfig",
        icon = "input",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/integration-downlink/"
)
public class ScIntegrationDownlinkNode implements ScNode {

    private IntegrationId integrationId;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        var config = ScNodeUtils.convert(configuration, ScIntegrationDownlinkConfiguration.class);
        if (config.getIntegrationId() == null) {
            throw new ScNodeException("Integration id is not set in the rule node configuration!");
        }
        integrationId = new IntegrationId(config.getIntegrationId());
        Integration integration = ctx.getPeContext().getIntegrationService().findIntegrationById(ctx.getTenantId(), integrationId);
        if (integration == null) {
            throw new ScNodeException("Integration with ID [" + integrationId + "] not found!");
        } else if (!integration.getTenantId().equals(ctx.getTenantId())) {
            throw new ScNodeException("Integration with ID [" + integrationId + "] belongs to different tenant!");
        }
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        if (integrationId != null) {
            ctx.getPeContext().pushToIntegration(integrationId, msg, new FutureCallback<>() {
                @Override
                public void onSuccess(@Nullable Void tmp) {
                    ctx.tellNext(msg, ScNodeConnectionType.SUCCESS);
                }

                @Override
                public void onFailure(Throwable t) {
                    ctx.tellFailure(msg, t);
                }
            });
        } else {
            ctx.tellNext(msg, ScNodeConnectionType.FAILURE);
        }
    }

    @Override
    public void destroy() {
        integrationId = null;
    }

}
