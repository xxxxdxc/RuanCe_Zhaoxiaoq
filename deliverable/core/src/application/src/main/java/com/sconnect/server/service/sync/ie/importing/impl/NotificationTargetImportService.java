// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.sync.ie.importing.impl;

import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.NotificationTargetId;
import com.sconnect.server.common.data.id.RoleId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UUIDBased;
import com.sconnect.server.common.data.notification.targets.NotificationTarget;
import com.sconnect.server.common.data.notification.targets.NotificationTargetType;
import com.sconnect.server.common.data.notification.targets.platform.CustomerUsersFilter;
import com.sconnect.server.common.data.notification.targets.platform.PlatformUsersNotificationTargetConfig;
import com.sconnect.server.common.data.notification.targets.platform.TenantAdministratorsFilter;
import com.sconnect.server.common.data.notification.targets.platform.UserGroupListFilter;
import com.sconnect.server.common.data.notification.targets.platform.UserListFilter;
import com.sconnect.server.common.data.notification.targets.platform.UserRoleFilter;
import com.sconnect.server.common.data.notification.targets.platform.UsersFilter;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.dao.notification.NotificationTargetService;
import com.sconnect.server.dao.service.ConstraintValidator;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesImportCtx;

import java.util.List;
import java.util.stream.Collectors;

@Service
@ScCoreComponent
@RequiredArgsConstructor
public class NotificationTargetImportService extends BaseEntityImportService<NotificationTargetId, NotificationTarget, EntityExportData<NotificationTarget>> {

    private final NotificationTargetService notificationTargetService;

    @Override
    protected void setOwner(TenantId tenantId, NotificationTarget notificationTarget, IdProvider idProvider) {
        notificationTarget.setTenantId(tenantId);
    }

    @Override
    protected NotificationTarget prepare(EntitiesImportCtx ctx, NotificationTarget notificationTarget, NotificationTarget oldNotificationTarget, EntityExportData<NotificationTarget> exportData, IdProvider idProvider) {
        if (notificationTarget.getConfiguration().getType() == NotificationTargetType.PLATFORM_USERS) {
            UsersFilter usersFilter = ((PlatformUsersNotificationTargetConfig) notificationTarget.getConfiguration()).getUsersFilter();
            switch (usersFilter.getType()) {
                case CUSTOMER_USERS:
                    CustomerUsersFilter customerUsersFilter = (CustomerUsersFilter) usersFilter;
                    customerUsersFilter.setCustomerId(idProvider.getInternalId(new CustomerId(customerUsersFilter.getCustomerId())).getId());
                    break;
                case USER_LIST:
                    UserListFilter userListFilter = (UserListFilter) usersFilter;
                    userListFilter.setUsersIds(List.of(ctx.getUser().getUuidId())); // user entities are not supported by VC; replacing with current user id
                    break;
                case USER_GROUP_LIST:
                    UserGroupListFilter userGroupListFilter = (UserGroupListFilter) usersFilter;
                    userGroupListFilter.setGroupsIds(userGroupListFilter.getGroupsIds().stream()
                            .map(EntityGroupId::new).map(idProvider::getInternalId)
                            .map(UUIDBased::getId).collect(Collectors.toList()));
                    break;
                case USER_ROLE:
                    UserRoleFilter userRoleFilter = (UserRoleFilter) usersFilter;
                    userRoleFilter.setRolesIds(userRoleFilter.getRolesIds().stream()
                            .map(RoleId::new).map(idProvider::getInternalId)
                            .map(UUIDBased::getId).collect(Collectors.toList()));
                    break;
                case TENANT_ADMINISTRATORS:
                    if (CollectionUtils.isNotEmpty(((TenantAdministratorsFilter) usersFilter).getTenantsIds()) ||
                            CollectionUtils.isNotEmpty(((TenantAdministratorsFilter) usersFilter).getTenantProfilesIds())) {
                        throw new IllegalArgumentException("Permission denied");
                    }
                    break;
                case SYSTEM_ADMINISTRATORS:
                    throw new AccessDeniedException("Permission denied");
            }
        }
        return notificationTarget;
    }

    @Override
    protected NotificationTarget saveOrUpdate(EntitiesImportCtx ctx, NotificationTarget notificationTarget, EntityExportData<NotificationTarget> exportData, IdProvider idProvider, CompareResult compareResult) {
        ConstraintValidator.validateFields(notificationTarget);
        return notificationTargetService.saveNotificationTarget(ctx.getTenantId(), notificationTarget);
    }

    @Override
    protected void onEntitySaved(User user, NotificationTarget savedEntity, NotificationTarget oldEntity) throws SconnectException {
        entityActionService.logEntityAction(user, savedEntity.getId(), savedEntity, null,
                oldEntity == null ? ActionType.ADDED : ActionType.UPDATED, null);
    }

    @Override
    protected NotificationTarget deepCopy(NotificationTarget notificationTarget) {
        return new NotificationTarget(notificationTarget);
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.NOTIFICATION_TARGET;
    }

}
