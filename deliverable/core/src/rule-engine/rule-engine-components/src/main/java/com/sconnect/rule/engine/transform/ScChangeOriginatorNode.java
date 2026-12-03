// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.transform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.util.EntitiesAlarmOriginatorIdAsyncLoader;
import com.sconnect.rule.engine.util.EntitiesByNameAndTypeLoader;
import com.sconnect.rule.engine.util.EntitiesRelatedEntityIdAsyncLoader;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;
import java.util.NoSuchElementException;

import static com.google.common.util.concurrent.Futures.immediateFuture;
import static com.sconnect.rule.engine.transform.OriginatorSource.ENTITY;
import static com.sconnect.rule.engine.transform.OriginatorSource.RELATED;

@Slf4j
@RuleNode(
        type = ComponentType.TRANSFORMATION,
        name = "change originator",
        configClazz = ScChangeOriginatorNodeConfiguration.class,
        version = 1,
        nodeDescription = "Change message originator to Tenant/Customer/Related Entity/Alarm Originator/Entity by name pattern.",
        nodeDetails = "Configuration: <ul><li><strong>Customer</strong> - use customer of incoming message originator as new originator. " +
                "Only for assigned to customer originators with one of the following type: 'User', 'Asset', 'Device'.</li>" +
                "<li><strong>Tenant</strong> - use current tenant as new originator.</li>" +
                "<li><strong>Related Entity</strong> - use related entity as new originator. Lookup based on configured relation query. " +
                "If multiple related entities are found, only first entity is used as new originator, other entities are discarded.</li>" +
                "<li><strong>Alarm Originator</strong> - use alarm originator as new originator. Only if incoming message originator is alarm entity.</li>" +
                "<li><strong>Entity by name pattern</strong> - specify entity type and name pattern of new originator. Following entity types are supported: " +
                "'Device', 'Asset', 'Entity View', 'Edge' or 'User'.</li></ul>" +
                "Output connections: <code>Success</code>, <code>Failure</code>.",
        configDirective = "scTransformationNodeChangeOriginatorConfig",
        icon = "find_replace",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/transformation/change-originator/"
)
public class ScChangeOriginatorNode extends ScAbstractTransformNode<ScChangeOriginatorNodeConfiguration> {

    @Override
    protected ScChangeOriginatorNodeConfiguration loadNodeConfiguration(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        var config = ScNodeUtils.convert(configuration, ScChangeOriginatorNodeConfiguration.class);
        validateConfig(config);
        return config;
    }

    @Override
    protected ListenableFuture<List<ScMsg>> transform(ScContext ctx, ScMsg msg) {
        ListenableFuture<? extends EntityId> newOriginatorFuture = getNewOriginator(ctx, msg);
        return Futures.transformAsync(newOriginatorFuture, newOriginator -> {
            if (newOriginator == null || newOriginator.isNullUid()) {
                return Futures.immediateFailedFuture(new NoSuchElementException("Failed to find new originator!"));
            }
            if (msg.getOriginator().equals(newOriginator)) {
                return Futures.immediateFuture(List.of(msg));
            }
            return immediateFuture(List.of(ctx.transformMsgOriginator(msg, newOriginator)));
        }, ctx.getDbCallbackExecutor());
    }

    private ListenableFuture<? extends EntityId> getNewOriginator(ScContext ctx, ScMsg msg) {
        switch (config.getOriginatorSource()) {
            case CUSTOMER:
                if (config.isPreserveOriginatorIfCustomer() && msg.getOriginator().getEntityType() == EntityType.CUSTOMER) {
                    return immediateFuture(msg.getOriginator());
                }
                return ctx.getEntityService().fetchEntityCustomerIdAsync(ctx.getTenantId(), msg.getOriginator())
                        .transform(customerIdOpt -> customerIdOpt.orElse(null), ctx.getDbCallbackExecutor());
            case TENANT:
                return immediateFuture(ctx.getTenantId());
            case RELATED:
                return EntitiesRelatedEntityIdAsyncLoader.findEntityAsync(ctx, msg.getOriginator(), config.getRelationsQuery());
            case ALARM_ORIGINATOR:
                return EntitiesAlarmOriginatorIdAsyncLoader.findEntityIdAsync(ctx, msg.getOriginator());
            case ENTITY:
                EntityType entityType = EntityType.valueOf(config.getEntityType());
                String entityName = ScNodeUtils.processPattern(config.getEntityNamePattern(), msg);
                try {
                    EntityId targetEntity = EntitiesByNameAndTypeLoader.findEntityId(ctx, entityType, entityName);
                    return immediateFuture(targetEntity);
                } catch (IllegalStateException e) {
                    return Futures.immediateFailedFuture(e);
                }
            default:
                return Futures.immediateFailedFuture(new IllegalStateException("Unexpected originator source " + config.getOriginatorSource()));
        }
    }

    private void validateConfig(ScChangeOriginatorNodeConfiguration conf) {
        if (conf.getOriginatorSource() == null) {
            log.debug("Originator source should be specified.");
            throw new IllegalArgumentException("Originator source should be specified.");
        }
        if (conf.getOriginatorSource().equals(RELATED) && conf.getRelationsQuery() == null) {
            log.debug("Relations query should be specified if 'Related entity' source is selected.");
            throw new IllegalArgumentException("Relations query should be specified if 'Related entity' source is selected.");
        }
        if (conf.getOriginatorSource().equals(ENTITY)) {
            if (conf.getEntityType() == null) {
                log.debug("Entity type should be specified if '{}' source is selected.", ENTITY);
                throw new IllegalArgumentException("Entity type should be specified if 'Entity by name pattern' source is selected.");
            }
            if (StringUtils.isEmpty(conf.getEntityNamePattern())) {
                log.debug("Name pattern should be specified if '{}' source is selected.", ENTITY);
                throw new IllegalArgumentException("Name pattern should be specified if 'Entity by name pattern' source is selected.");
            }
            EntitiesByNameAndTypeLoader.checkEntityType(EntityType.valueOf(conf.getEntityType()));
        }
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        boolean hasChanges = false;
        switch (fromVersion) {
            case 0:
                ObjectNode oldConfig = (ObjectNode) oldConfiguration;
                if (!oldConfiguration.has("preserveOriginatorIfCustomer")) {
                    oldConfig.put("preserveOriginatorIfCustomer", true);
                    hasChanges = true;
                }
            default:
                break;
        }
        return new ScPair<>(hasChanges, oldConfiguration);
    }

}
