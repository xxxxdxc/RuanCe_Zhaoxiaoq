// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.entity.relation;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.dao.relation.RelationService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;

@Service
@ScCoreComponent
@AllArgsConstructor
public class DefaultScEntityRelationService extends AbstractScEntityService implements ScEntityRelationService {

    private final RelationService relationService;

    @Override
    public EntityRelation save(TenantId tenantId, CustomerId customerId, EntityRelation relation, User user) throws SconnectException {
        ActionType actionType = ActionType.RELATION_ADD_OR_UPDATE;
        try {
            var savedRelation = relationService.saveRelation(tenantId, relation);
            logEntityActionService.logEntityRelationAction(tenantId, customerId,
                    savedRelation, user, actionType, null, savedRelation);
            return savedRelation;
        } catch (Exception e) {
            logEntityActionService.logEntityRelationAction(tenantId, customerId,
                    relation, user, actionType, e, relation);
            throw e;
        }
    }

    @Override
    public EntityRelation delete(TenantId tenantId, CustomerId customerId, EntityRelation relation, User user) throws SconnectException {
        ActionType actionType = ActionType.RELATION_DELETED;
        try {
            var found = relationService.deleteRelation(tenantId, relation.getFrom(), relation.getTo(), relation.getType(), relation.getTypeGroup());
            if (found == null) {
                throw new SconnectException("Requested item wasn't found!", SconnectErrorCode.ITEM_NOT_FOUND);
            }
            logEntityActionService.logEntityRelationAction(tenantId, customerId, found, user, actionType, null, found);
            return found;
        } catch (Exception e) {
            logEntityActionService.logEntityRelationAction(tenantId, customerId,
                    relation, user, actionType, e, relation);
            throw e;
        }
    }

    @Override
    public void deleteCommonRelations(TenantId tenantId, CustomerId customerId, EntityId entityId, User user) {
        try {
            relationService.deleteEntityCommonRelations(tenantId, entityId);
            logEntityActionService.logEntityAction(tenantId, entityId, null, customerId, ActionType.RELATIONS_DELETED, user);
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, entityId, null, customerId,
                    ActionType.RELATIONS_DELETED, user, e);
            throw e;
        }
    }

}
