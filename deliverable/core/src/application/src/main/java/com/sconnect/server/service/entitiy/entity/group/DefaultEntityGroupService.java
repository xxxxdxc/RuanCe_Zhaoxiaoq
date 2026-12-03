// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.entity.group;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.group.EntityGroupInfo;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.permission.GroupPermission;
import com.sconnect.server.common.data.role.Role;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.grouppermission.GroupPermissionService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;
import com.sconnect.server.service.security.permission.UserPermissionsService;

import java.util.Optional;

@Service
@ScCoreComponent
@AllArgsConstructor
public class DefaultEntityGroupService extends AbstractScEntityService implements ScEntityGroupService {

    private final GroupPermissionService groupPermissionService;
    private final UserPermissionsService userPermissionsService;
    private final EntityGroupService entityGroupService;

    @Override
    public EntityGroupInfo save(TenantId tenantId, EntityId parentEntityId, EntityGroup entityGroup, User user) throws Exception {
        ActionType actionType = entityGroup.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        try {
            EntityGroup savedEntityGroup = checkNotNull(entityGroupService.saveEntityGroup(tenantId, parentEntityId, entityGroup));
            autoCommit(user, savedEntityGroup.getType(), savedEntityGroup.getId());

            logEntityActionService.logEntityAction(tenantId, savedEntityGroup.getId(), savedEntityGroup, null, actionType, user);
            return checkNotNull(entityGroupService.findEntityGroupInfoById(tenantId, savedEntityGroup.getId()));
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.ENTITY_GROUP), entityGroup, null, actionType, user, e);
            throw e;
        }
    }

    @Override
    public void delete(TenantId tenantId, EntityGroup entityGroup, User user) throws SconnectException {
        ActionType actionType = ActionType.DELETED;
        EntityGroupId entityGroupId = entityGroup.getId();
        try {
            entityGroupService.deleteEntityGroup(tenantId, entityGroupId);
            logEntityActionService.logEntityAction(tenantId, entityGroupId, entityGroup, null,
                    actionType, user, entityGroupId.getId().toString());
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.ENTITY_GROUP), entityGroup,
                    null, actionType, user, e, entityGroupId.getId().toString());
            throw e;
        }
    }

    @Override
    public EntityId makePublic(TenantId tenantId, EntityGroup entityGroup, User user) throws SconnectException {
        checkPublicEntityGroupType(entityGroup.getType());

        if (entityGroup.isPublic()) {
            throw new SconnectException("Entity group is already public!", SconnectErrorCode.BAD_REQUEST_PARAMS);
        }

        GroupPermission groupPermission = new GroupPermission();
        groupPermission.setPublic(true);
        groupPermission.setTenantId(tenantId);

        EntityGroup publicUsers = customerService.findOrCreatePublicUserGroup(tenantId, user.getOwnerId());
        Role publicUserEntityGroupRole = customerService.findOrCreatePublicUserEntityGroupRole(tenantId, user.getOwnerId());

        groupPermission.setRoleId(publicUserEntityGroupRole.getId());
        groupPermission.setUserGroupId(publicUsers.getId());
        groupPermission.setEntityGroupId(entityGroup.getId());
        groupPermission.setEntityGroupType(entityGroup.getType());

        EntityId publicCustomerId = publicUsers.getOwnerId();

        JsonNode additionalInfo = entityGroup.getAdditionalInfo();
        if (additionalInfo == null || additionalInfo instanceof NullNode) {
            additionalInfo = JacksonUtil.newObjectNode();
        }
        ((ObjectNode) additionalInfo).put("isPublic", true);
        ((ObjectNode) additionalInfo).put("publicCustomerId", publicCustomerId.getId().toString());
        entityGroup.setAdditionalInfo(additionalInfo);

        GroupPermission savedGroupPermission = groupPermissionService.saveGroupPermission(tenantId, groupPermission);
        entityGroupService.saveEntityGroup(tenantId, entityGroup.getOwnerId(), entityGroup);
        userPermissionsService.onGroupPermissionUpdated(savedGroupPermission);

        logEntityActionService.logEntityAction(tenantId, entityGroup.getId(), null,
                ActionType.MADE_PUBLIC, user, entityGroup.getId().toString(), entityGroup.getName());
        return publicCustomerId;
    }

    @Override
    public void makePrivate(TenantId tenantId, EntityGroup entityGroup, User user) throws SconnectException {
        checkPublicEntityGroupType(entityGroup.getType());

        if (!entityGroup.isPublic()) {
            throw new SconnectException("Entity group is not public!", SconnectErrorCode.BAD_REQUEST_PARAMS);
        }

        Optional<GroupPermission> groupPermission = groupPermissionService.findPublicGroupPermissionByTenantIdAndEntityGroupId(tenantId, entityGroup.getId());
        if (groupPermission.isPresent()) {
            EntityGroup updatedEntityGroup = groupPermissionService.deleteGroupPermission(tenantId, groupPermission.get().getId());
            if (updatedEntityGroup != null) {
                entityGroup = updatedEntityGroup;
            }
            userPermissionsService.onGroupPermissionDeleted(groupPermission.get());
        }

        JsonNode additionalInfo = entityGroup.getAdditionalInfo();
        if (additionalInfo == null) {
            additionalInfo = JacksonUtil.newObjectNode();
        }
        ((ObjectNode) additionalInfo).put("isPublic", false);
        ((ObjectNode) additionalInfo).put("publicCustomerId", "");
        entityGroup.setAdditionalInfo(additionalInfo);

        entityGroup = entityGroupService.saveEntityGroup(tenantId, entityGroup.getOwnerId(), entityGroup);

        logEntityActionService.logEntityAction(tenantId, entityGroup.getId(), null,
                ActionType.MADE_PRIVATE, user, entityGroup.getId().toString(), entityGroup.getName());
    }

    private EntityType checkPublicEntityGroupType(EntityType groupType) throws SconnectException {
        if (groupType == null) {
            throw new SconnectException("EntityGroup type is required!", SconnectErrorCode.BAD_REQUEST_PARAMS);
        }
        if (groupType != EntityType.ASSET && groupType != EntityType.DEVICE
                && groupType != EntityType.ENTITY_VIEW && groupType != EntityType.EDGE && groupType != EntityType.DASHBOARD) {
            throw new SconnectException("Invalid entityGroup type '" + groupType + "'! Only entity groups of types 'ASSET', 'DEVICE', 'ENTITY_VIEW' or 'DASHBOARD' can be public.", SconnectErrorCode.BAD_REQUEST_PARAMS);
        }
        return groupType;
    }

}
