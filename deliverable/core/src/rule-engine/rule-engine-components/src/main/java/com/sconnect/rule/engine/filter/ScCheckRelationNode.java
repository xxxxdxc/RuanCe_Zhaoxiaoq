// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.common.data.relation.EntitySearchDirection;
import com.sconnect.server.common.data.relation.RelationTypeGroup;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;

import static com.sconnect.common.util.DonAsynchron.withCallback;

@RuleNode(
        type = ComponentType.FILTER,
        name = "check relation presence",
        configClazz = ScCheckRelationNodeConfiguration.class,
        version = 1,
        relationTypes = {ScNodeConnectionType.TRUE, ScNodeConnectionType.FALSE},
        nodeDescription = "Checks the presence of the relation between the originator of the message and other entities.",
        nodeDetails = "If 'check relation to specific entity' is selected, you should specify a related entity. " +
                "Otherwise, the rule node checks the presence of a relation to any entity. " +
                "In both cases, relation lookup is based on configured direction and type.<br><br>" +
                "Output connections: <code>True</code>, <code>False</code>, <code>Failure</code>",
        configDirective = "scFilterNodeCheckRelationConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/filter/check-relation-presence/"
)
public class ScCheckRelationNode implements ScNode {

    private ScCheckRelationNodeConfiguration config;
    private EntityId singleEntityId;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        this.config = ScNodeUtils.convert(configuration, ScCheckRelationNodeConfiguration.class);
        if (config.isCheckForSingleEntity()) {
            if (StringUtils.isEmpty(config.getEntityType()) || StringUtils.isEmpty(config.getEntityId())) {
                throw new ScNodeException("Entity should be specified!");
            }
            this.singleEntityId = EntityIdFactory.getByTypeAndId(config.getEntityType(), config.getEntityId());
            ctx.checkTenantEntity(singleEntityId);
        }
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) throws ScNodeException {
        ListenableFuture<Boolean> checkRelationFuture = config.isCheckForSingleEntity() ?
                processSingle(ctx, msg) : processList(ctx, msg);
        withCallback(checkRelationFuture,
                filterResult -> ctx.tellNext(msg, filterResult ? ScNodeConnectionType.TRUE : ScNodeConnectionType.FALSE),
                t -> ctx.tellFailure(msg, t), ctx.getDbCallbackExecutor());
    }

    private ListenableFuture<Boolean> processSingle(ScContext ctx, ScMsg msg) {
        EntityId from;
        EntityId to;
        if (EntitySearchDirection.FROM.name().equals(config.getDirection())) {
            to = singleEntityId;
            from = msg.getOriginator();
        } else {
            from = singleEntityId;
            to = msg.getOriginator();
        }
        return ctx.getRelationService().checkRelationAsync(ctx.getTenantId(), from, to, config.getRelationType(), RelationTypeGroup.COMMON);
    }

    private ListenableFuture<Boolean> processList(ScContext ctx, ScMsg msg) {
        ListenableFuture<List<EntityRelation>> relationListFuture = EntitySearchDirection.FROM.name().equals(config.getDirection()) ?
                ctx.getRelationService().findByFromAndTypeAsync(ctx.getTenantId(), msg.getOriginator(), config.getRelationType(), RelationTypeGroup.COMMON) :
                ctx.getRelationService().findByToAndTypeAsync(ctx.getTenantId(), msg.getOriginator(), config.getRelationType(), RelationTypeGroup.COMMON);
        return Futures.transformAsync(relationListFuture, this::isEmptyList, ctx.getDbCallbackExecutor());
    }

    private ListenableFuture<Boolean> isEmptyList(List<EntityRelation> entityRelations) {
        return entityRelations.isEmpty() ? Futures.immediateFuture(false) : Futures.immediateFuture(true);
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        if (fromVersion == 0) {
            var newConfigObjectNode = (ObjectNode) oldConfiguration;
            var directionPropertyName = "direction";
            if (!newConfigObjectNode.has(directionPropertyName)) {
                throw new ScNodeException("property to update: '" + directionPropertyName + "' doesn't exists in configuration!");
            }
            String direction = newConfigObjectNode.get(directionPropertyName).asText();
            if (EntitySearchDirection.TO.name().equals(direction)) {
                newConfigObjectNode.put(directionPropertyName, EntitySearchDirection.FROM.name());
                return new ScPair<>(true, newConfigObjectNode);
            }
            if (EntitySearchDirection.FROM.name().equals(direction)) {
                newConfigObjectNode.put(directionPropertyName, EntitySearchDirection.TO.name());
                return new ScPair<>(true, newConfigObjectNode);
            }
            throw new ScNodeException("property to update: '" + directionPropertyName + "' has invalid value!");
        }
        return new ScPair<>(false, oldConfiguration);
    }

}
