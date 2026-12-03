// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.util.ScMsgSource;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;

@RuleNode(
        type = ComponentType.ENRICHMENT,
        name = "tenant details",
        configClazz = ScGetTenantDetailsNodeConfiguration.class,
        version = 1,
        nodeDescription = "Adds message originator tenant details into message or message metadata",
        nodeDetails = "Useful when we need to retrieve contact information from your tenant " +
                "such as email, phone, address, etc., for notifications via email, SMS, and other notification providers.<br><br>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        configDirective = "scEnrichmentNodeEntityDetailsConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/enrichment/tenant-details/"
)
public class ScGetTenantDetailsNode extends ScAbstractGetEntityDetailsNode<ScGetTenantDetailsNodeConfiguration, TenantId> {

    private static final String TENANT_PREFIX = "tenant_";

    @Override
    protected ScGetTenantDetailsNodeConfiguration loadNodeConfiguration(ScNodeConfiguration configuration) throws ScNodeException {
        var config = ScNodeUtils.convert(configuration, ScGetTenantDetailsNodeConfiguration.class);
        checkIfDetailsListIsNotEmptyOrElseThrow(config.getDetailsList());
        return config;
    }

    @Override
    protected String getPrefix() {
        return TENANT_PREFIX;
    }

    @Override
    protected ListenableFuture<Tenant> getContactBasedFuture(ScContext ctx, ScMsg msg) {
        return ctx.getTenantService().findTenantByIdAsync(ctx.getTenantId(), ctx.getTenantId());
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        return fromVersion == 0 ?
                upgradeRuleNodesWithOldPropertyToUseFetchTo(
                        oldConfiguration,
                        "addToMetadata",
                        ScMsgSource.METADATA.name(),
                        ScMsgSource.DATA.name()) :
                new ScPair<>(false, oldConfiguration);
    }

}
