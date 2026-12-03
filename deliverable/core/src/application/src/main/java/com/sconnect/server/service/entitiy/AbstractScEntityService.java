// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.GroupEntity;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.alarm.AlarmService;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.dao.edge.EdgeService;
import com.sconnect.server.dao.entity.EntityService;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.model.ModelConstants;
import com.sconnect.server.service.sync.versioncontrol.EntitiesVersionControlService;
import com.sconnect.server.service.telemetry.AlarmSubscriptionService;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
public abstract class AbstractScEntityService {

    @Autowired
    private Environment env;

    @Autowired(required = false)
    protected ScLogEntityActionService logEntityActionService;
    @Autowired(required = false)
    protected EdgeService edgeService;
    @Autowired
    protected AlarmService alarmService;
    @Autowired
    @Lazy
    protected AlarmSubscriptionService alarmSubscriptionService;
    @Autowired
    protected CustomerService customerService;
    @Autowired
    protected ScClusterService scClusterService;
    @Autowired
    protected EntityGroupService entityGroupService;
    @Autowired(required = false)
    @Lazy
    private EntitiesVersionControlService vcService;
    @Autowired
    protected EntityService entityService;

    protected boolean isTestProfile() {
        return Set.of(this.env.getActiveProfiles()).contains("test");
    }

    protected <T> T checkNotNull(T reference) throws SconnectException {
        return checkNotNull(reference, "Requested item wasn't found!");
    }

    protected <T> T checkNotNull(T reference, String notFoundMessage) throws SconnectException {
        if (reference == null) {
            throw new SconnectException(notFoundMessage, SconnectErrorCode.ITEM_NOT_FOUND);
        }
        return reference;
    }

    protected <T> T checkNotNull(Optional<T> reference) throws SconnectException {
        return checkNotNull(reference, "Requested item wasn't found!");
    }

    protected <T> T checkNotNull(Optional<T> reference, String notFoundMessage) throws SconnectException {
        if (reference.isPresent()) {
            return reference.get();
        } else {
            throw new SconnectException(notFoundMessage, SconnectErrorCode.ITEM_NOT_FOUND);
        }
    }

    protected <I extends EntityId> I emptyId(EntityType entityType) {
        return (I) EntityIdFactory.getByTypeAndUuid(entityType, ModelConstants.NULL_UUID);
    }

    protected <I extends EntityId> I getOrEmptyId(I entityId, EntityType entityType) {
        return entityId == null ? emptyId(entityType) : entityId;
    }

    protected <I extends EntityId, T extends GroupEntity<I>> void createOrUpdateGroupEntity(TenantId tenantId, T entity, List<EntityGroup> entityGroups,
                                                                                            ActionType actionType, User user) {
        EntityId entityId = entity.getId();
        CustomerId customerId = entity.getCustomerId();
        if (entityGroups != null && actionType == ActionType.ADDED) {
            for (EntityGroup entityGroup : entityGroups) {
                EntityGroupId entityGroupId = entityGroup.getId();
                entityGroupService.addEntityToEntityGroup(tenantId, entityGroupId, entityId);
                logEntityActionService.logEntityAction(tenantId, entityId, entity, customerId, ActionType.ADDED_TO_ENTITY_GROUP,
                        user, entityId.toString(), entityGroupId.toString(), entityGroup.getName());
            }
        }
        logEntityActionService.logEntityAction(tenantId, entityId, entity, customerId, actionType, user);
    }

    protected ListenableFuture<UUID> autoCommit(User user, EntityId entityId) {
        if (vcService != null) {
            return vcService.autoCommit(user, entityId);
        } else {
            // We do not support auto-commit for rule engine
            return Futures.immediateFailedFuture(new RuntimeException("Operation not supported!"));
        }
    }

    protected ListenableFuture<UUID> autoCommit(User user, EntityType entityType, List<UUID> entityIds) {
        if (vcService != null) {
            return vcService.autoCommit(user, entityType, entityIds);
        } else {
            // We do not support auto-commit for rule engine
            return Futures.immediateFailedFuture(new RuntimeException("Operation not supported!"));
        }
    }

    protected ListenableFuture<UUID> autoCommit(User user, EntityType entityType, EntityGroupId groupId) throws Exception {
        if (vcService != null) {
            return vcService.autoCommit(user, entityType, groupId);
        } else {
            // We do not support auto-commit for rule engine
            return Futures.immediateFailedFuture(new RuntimeException("Operation not supported!"));
        }
    }

}
