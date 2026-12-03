// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.action;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.relation.EntitySearchDirection;
import com.sconnect.server.common.data.relation.RelationTypeGroup;
import com.sconnect.server.common.msg.ScMsg;

import static com.sconnect.common.util.DonAsynchron.withCallback;

@RuleNode(
        type = ComponentType.ACTION,
        name = "delete relation",
        configClazz = ScDeleteRelationNodeConfiguration.class,
        nodeDescription = "Deletes relation with the incoming message originator based on the configured direction and type.",
        nodeDetails = "Useful when you need to remove relations between entities dynamically depending on incoming message payload, " +
                "message originator type, name, etc.<br><br>" +
                "If <strong>Delete relation with specific entity</strong> enabled, target entity to delete relation with should be specified. " +
                "Otherwise, rule node will delete all relations with the message originator based on the configured direction and type.<br><br>" +
                "Target entity configuration: " +
                "<ul><li><strong>Device</strong> - use a device with the specified name as the target entity to delete relation with.</li>" +
                "<li><strong>Asset</strong> - use an asset with the specified name as the target entity to delete relation with.</li>" +
                "<li><strong>Entity View</strong> - use entity view with the specified name as the target entity to delete relation with.</li>" +
                "<li><strong>Tenant</strong> - use current tenant as target entity to delete relation with.</li>" +
                "<li><strong>Customer</strong> - use customer with the specified title as the target entity to delete relation with.</li>" +
                "<li><strong>Dashboard</strong> - use a dashboard with the specified title as the target entity to delete relation with.</li>" +
                "<li><strong>User</strong> - use a user with the specified email as the target entity to delete relation with.</li>" +
                "<li><strong>Edge</strong> - use an edge with the specified name as the target entity to delete relation with.</li></ul>" +
                "Output connections: <code>Success</code> - If the relation(s) successfully deleted, otherwise <code>Failure</code>.",
        configDirective = "scActionNodeDeleteRelationConfig",
        icon = "remove_circle",
        version = 1,
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/delete-relation/"
)
public class ScDeleteRelationNode extends ScAbstractRelationActionNode<ScDeleteRelationNodeConfiguration> {

    @Override
    protected ScDeleteRelationNodeConfiguration loadEntityNodeActionConfig(ScNodeConfiguration configuration) throws ScNodeException {
        var deleteRelationNodeConfiguration = ScNodeUtils.convert(configuration, ScDeleteRelationNodeConfiguration.class);
        if (!deleteRelationNodeConfiguration.isDeleteForSingleEntity()) {
            return deleteRelationNodeConfiguration;
        }
        checkIfConfigEntityTypeIsSupported(deleteRelationNodeConfiguration.getEntityType());
        return deleteRelationNodeConfiguration;
    }

    @Override
    protected boolean createEntityIfNotExists() {
        return false;
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        ListenableFuture<Boolean> deleteResultFuture = config.isDeleteForSingleEntity() ?
                Futures.transformAsync(getTargetEntityId(ctx, msg), targetEntityId ->
                        deleteRelationToSpecificEntity(ctx, msg, targetEntityId), MoreExecutors.directExecutor()) :
                deleteRelationsByTypeAndDirection(ctx, msg, ctx.getDbCallbackExecutor());
        withCallback(deleteResultFuture, deleted -> {
                    if (deleted) {
                        ctx.tellSuccess(msg);
                        return;
                    }
                    ctx.tellFailure(msg, new RuntimeException("Failed to delete relation(s) with originator!"));
                },
                t -> ctx.tellFailure(msg, t), MoreExecutors.directExecutor());
    }

    private ListenableFuture<Boolean> deleteRelationToSpecificEntity(ScContext ctx, ScMsg msg, EntityId targetEntityId) {
        EntityId fromId;
        EntityId toId;
        if (EntitySearchDirection.FROM.equals(config.getDirection())) {
            fromId = msg.getOriginator();
            toId = targetEntityId;
        } else {
            toId = msg.getOriginator();
            fromId = targetEntityId;
        }
        var relationType = processPattern(msg, config.getRelationType());
        var tenantId = ctx.getTenantId();
        var relationService = ctx.getRelationService();
        return Futures.transformAsync(relationService.checkRelationAsync(tenantId, fromId, toId, relationType, RelationTypeGroup.COMMON),
                relationExists -> {
                    if (relationExists) {
                        return relationService.deleteRelationAsync(tenantId, fromId, toId, relationType, RelationTypeGroup.COMMON);
                    }
                    return Futures.immediateFuture(true);
                }, MoreExecutors.directExecutor());
    }

}
