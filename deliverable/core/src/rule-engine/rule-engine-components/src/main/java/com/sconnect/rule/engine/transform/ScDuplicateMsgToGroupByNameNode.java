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
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.IdBased;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;

@RuleNode(
        type = ComponentType.TRANSFORMATION,
        name = "duplicate to group by name",
        version = 1,
        configClazz = ScDuplicateMsgToGroupByNameNodeConfiguration.class,
        nodeDescription = "Duplicates message to all entities belonging to resolved Entity group",
        nodeDetails = "Entities are fetched from entity group that is detected according to the configuration. " +
                "When <b>\"search entity group on Tenant level only\"</b> is enabled, the search is restricted to the Tenant level only. " +
                "If <b>\"consider originator as a group owner\"</b> is enabled and the originator is a Tenant or Customer, the search starts from the originator's level and goes up the hierarchy to the tenant level if the group isn't found. " +
                "Otherwise, the search starts at the same level as the message originator's owner. " +
                "Entity group is dynamically resolved based on it's name and type. " +
                "For each entity from group new message is created with entity as originator " +
                "and message parameters copied from original message.<br><br>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        configDirective = "scTransformationNodeDuplicateToGroupByNameConfig",
        icon = "call_split",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/transformation/duplicate-to-group-by-name/"
)
public class ScDuplicateMsgToGroupByNameNode extends ScAbstractDuplicateMsgNode<ScDuplicateMsgToGroupByNameNodeConfiguration> {

    private static final String CONSIDER_MESSAGE_ORIGINATOR_AS_A_GROUP_OWNER = "considerMessageOriginatorAsAGroupOwner";

    @Override
    protected ScDuplicateMsgToGroupByNameNodeConfiguration loadNodeConfiguration(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        var config = ScNodeUtils.convert(configuration, ScDuplicateMsgToGroupByNameNodeConfiguration.class);
        if (Resource.groupResourceFromGroupType(config.getGroupType()) == null) {
            throw new IllegalArgumentException("Entity Type :" + config.getGroupType() + " is not a group entity. " +
                    "Only " + EntityType.GROUP_ENTITY_TYPES + " types are allowed!");
        }
        if (StringUtils.isEmpty(config.getGroupName())) {
            throw new IllegalArgumentException("Group name should be specified!");
        }
        return config;
    }

    @Override
    protected ListenableFuture<List<ScMsg>> transform(ScContext ctx, ScMsg msg) {
        return duplicate(ctx, msg);
    }

    @Override
    protected ListenableFuture<List<EntityId>> getNewOriginators(ScContext ctx, ScMsg msg) {
        String groupName = ScNodeUtils.processPattern(config.getGroupName(), msg);
        var entityGroupId = detectTargetEntityGroupId(ctx, msg.getOriginator(), groupName);
        return ctx.getPeContext().getEntityGroupService().findAllEntityIdsAsync(ctx.getTenantId(), entityGroupId, new PageLink(Integer.MAX_VALUE));
    }

    private EntityGroupId detectTargetEntityGroupId(ScContext ctx, EntityId originator, String groupName) {
        if (config.isSearchEntityGroupForTenantOnly()) {
            return tryFindGroupByOwnerId(ctx, ctx.getTenantId(), groupName);
        }
        if (config.isConsiderMessageOriginatorAsAGroupOwner() &&
                (originator.getEntityType() == EntityType.TENANT ||
                        originator.getEntityType() == EntityType.CUSTOMER)) {
            return tryFindGroupByOwnerId(ctx, originator, groupName);
        }
        return tryFindGroupByOwnerId(ctx, ctx.getPeContext().getOwner(ctx.getTenantId(), originator), groupName);
    }

    private EntityGroupId tryFindGroupByOwnerId(ScContext ctx, EntityId ownerId, String groupName) {
        EntityGroupId entityGroupId = ctx.getPeContext().getEntityGroupService()
                .findEntityGroupByTypeAndName(ctx.getTenantId(), ownerId, config.getGroupType(), groupName)
                .map(IdBased::getId).orElse(null);
        if (entityGroupId != null) {
            return entityGroupId;
        } else {
            if (!EntityType.TENANT.equals(ownerId.getEntityType())) {
                return tryFindGroupByOwnerId(ctx, ctx.getPeContext().getOwner(ctx.getTenantId(), ownerId), groupName);
            } else {
                throw new RuntimeException("Can't find group with type: " + config.getGroupType() + " name: " + groupName + "!");
            }
        }
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        boolean hasChanges = false;
        if (fromVersion == 0) {
            if (!oldConfiguration.has(CONSIDER_MESSAGE_ORIGINATOR_AS_A_GROUP_OWNER)) {
                hasChanges = true;
                ((ObjectNode) oldConfiguration).put(CONSIDER_MESSAGE_ORIGINATOR_AS_A_GROUP_OWNER, false);
            }
        }
        return new ScPair<>(hasChanges, oldConfiguration);
    }

}
