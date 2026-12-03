// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.transform;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.util.EntitiesRelatedEntityIdAsyncLoader;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;

@RuleNode(
        type = ComponentType.TRANSFORMATION,
        name = "duplicate to related",
        configClazz = ScDuplicateMsgToRelatedNodeConfiguration.class,
        nodeDescription = "Duplicates message to related entities fetched by relation query",
        nodeDetails = "Related entities found using configured relation direction and Relation type. " +
                "For each found related entity new message is created with related entity as originator" +
                " and message parameters copied from original message.<br><br>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        configDirective = "scTransformationNodeDuplicateToRelatedConfig",
        icon = "call_split",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/transformation/duplicate-to-related/"
)
public class ScDuplicateMsgToRelatedNode extends ScAbstractDuplicateMsgNode<ScDuplicateMsgToRelatedNodeConfiguration> {

    @Override
    protected ScDuplicateMsgToRelatedNodeConfiguration loadNodeConfiguration(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        var config = ScNodeUtils.convert(configuration, ScDuplicateMsgToRelatedNodeConfiguration.class);
        if (config.getRelationsQuery() == null) {
            throw new IllegalArgumentException("Relation query should be specified!");
        }
        return config;
    }

    @Override
    protected ListenableFuture<List<ScMsg>> transform(ScContext ctx, ScMsg msg) {
        return duplicate(ctx, msg);
    }

    @Override
    protected ListenableFuture<List<EntityId>> getNewOriginators(ScContext ctx, ScMsg msg) {
        var newOriginatorsFuture = EntitiesRelatedEntityIdAsyncLoader.findEntitiesAsync(ctx, msg.getOriginator(), config.getRelationsQuery());
        return Futures.transform(newOriginatorsFuture, newOriginators -> {
            if (newOriginators == null || newOriginators.isEmpty()) {
                throw new RuntimeException("No related entities were found!");
            }
            return newOriginators;
        }, MoreExecutors.directExecutor());
    }

}
