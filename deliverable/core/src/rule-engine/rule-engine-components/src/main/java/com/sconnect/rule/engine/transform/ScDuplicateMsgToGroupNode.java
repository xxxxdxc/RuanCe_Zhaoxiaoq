// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.transform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;

@RuleNode(
        type = ComponentType.TRANSFORMATION,
        name = "duplicate to group",
        version = 1,
        configClazz = ScDuplicateMsgToGroupNodeConfiguration.class,
        nodeDescription = "Duplicates message to all entities belonging to specific entity group",
        nodeDetails = "Entities are fetched from entity group that is detected according to the configuration. " +
                "Entity group can be specified directly or can be message originator entity itself. " +
                "For each entity from group new message is created with entity as originator " +
                "and message parameters copied from original message.<br><br>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        configDirective = "scTransformationNodeDuplicateToGroupConfig",
        icon = "call_split",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/transformation/duplicate-to-group/"
)
public class ScDuplicateMsgToGroupNode extends ScAbstractDuplicateMsgNode<ScDuplicateMsgToGroupNodeConfiguration> {

    static final String GROUP_OWNER_ID_KEY = "groupOwnerId";

    @Override
    protected ScDuplicateMsgToGroupNodeConfiguration loadNodeConfiguration(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        var config = ScNodeUtils.convert(configuration, ScDuplicateMsgToGroupNodeConfiguration.class);
        if (!config.isEntityGroupIsMessageOriginator()) {
            if (config.getEntityGroupId() == null || config.getEntityGroupId().isNullUid()) {
                throw new IllegalArgumentException("EntityGroupId should be specified!");
            }
            ctx.checkTenantEntity(config.getEntityGroupId());
        }
        return config;
    }

    @Override
    protected ListenableFuture<List<ScMsg>> transform(ScContext ctx, ScMsg msg) {
        return duplicate(ctx, msg);
    }

    @Override
    protected ListenableFuture<List<EntityId>> getNewOriginators(ScContext ctx, ScMsg msg) {
        return ctx.getPeContext().getEntityGroupService().findAllEntityIdsAsync(ctx.getTenantId(), detectTargetEntityGroupId(msg.getOriginator()), new PageLink(Integer.MAX_VALUE));
    }

    private EntityGroupId detectTargetEntityGroupId(EntityId original) {
        if (config.isEntityGroupIsMessageOriginator()) {
            if (EntityType.ENTITY_GROUP.equals(original.getEntityType())) {
                return new EntityGroupId(original.getId());
            } else {
                throw new RuntimeException("Message originator is not an entity group!");
            }
        } else {
            return config.getEntityGroupId();
        }
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        boolean hasChanges = false;
        switch (fromVersion) {
            case 0:
                if (oldConfiguration.has(GROUP_OWNER_ID_KEY)) {
                    hasChanges = true;
                    ((ObjectNode) oldConfiguration).remove(GROUP_OWNER_ID_KEY);
                }
                break;
            default:
                break;
        }
        return new ScPair<>(hasChanges, oldConfiguration);
    }

}
