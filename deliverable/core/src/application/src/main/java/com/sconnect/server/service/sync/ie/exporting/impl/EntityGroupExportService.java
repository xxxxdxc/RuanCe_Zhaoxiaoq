// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.sync.ie.exporting.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.ota.DeviceGroupOtaPackage;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.permission.GroupPermission;
import com.sconnect.server.common.data.role.Role;
import com.sconnect.server.common.data.sync.ie.EntityGroupExportData;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.grouppermission.GroupPermissionService;
import com.sconnect.server.dao.ota.DeviceGroupOtaPackageService;
import com.sconnect.server.dao.role.RoleService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesExportCtx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.sconnect.server.service.sync.ie.importing.impl.EntityGroupImportService.CONFIG_PROCESSED_FIELDS_PATTERN;

@Service
@ScCoreComponent
@RequiredArgsConstructor
public class EntityGroupExportService extends BaseEntityExportService<EntityGroupId, EntityGroup, EntityGroupExportData> {

    private final GroupPermissionService groupPermissionService;
    private final RoleService roleService;
    private final DeviceGroupOtaPackageService deviceGroupOtaPackageService;
    private final EntityGroupService entityGroupService;

    @Override
    protected void setAdditionalExportData(EntitiesExportCtx<?> ctx, EntityGroup entityGroup, EntityGroupExportData exportData) throws SconnectException {
        super.setAdditionalExportData(ctx, entityGroup, exportData);
        var exportSettings = ctx.getSettings();
        exportData.setGroupEntities(exportSettings.isExportGroupEntities());
        if (exportSettings.isEmbedGroupMembers() && exportSettings.isExportGroupEntities() && !entityGroup.isGroupAll()) {
            exportData.setMemberIds(collectMemberIds(ctx, entityGroup));
        }
        if (exportSettings.isExportPermissions() && entityGroup.getType() == EntityType.USER) {
            List<GroupPermission> permissions = groupPermissionService.findGroupPermissionListByTenantIdAndUserGroupId(ctx.getTenantId(), entityGroup.getId()).stream()
                    .filter(permission -> {
                        Role role = roleService.findRoleById(ctx.getTenantId(), permission.getRoleId());
                        return !role.getOwnerId().equals(TenantId.SYS_TENANT_ID);
                    })
                    .peek(permission -> {
                        permission.setUserGroupId(getExternalIdOrElseInternal(ctx, permission.getUserGroupId()));
                        permission.setRoleId(getExternalIdOrElseInternal(ctx, permission.getRoleId()));
                        permission.setEntityGroupId(getExternalIdOrElseInternal(ctx, permission.getEntityGroupId()));
                    })
                    .collect(Collectors.toList());
            exportData.setPermissions(permissions);
        }
        if (entityGroup.getType() == EntityType.DEVICE) {
            List<DeviceGroupOtaPackage> packages = deviceGroupOtaPackageService.findDeviceGroupOtaPackageByGroupId(entityGroup.getId())
                    .stream()
                    .filter(Objects::nonNull)
                    .peek(pkg -> {
                        pkg.setOtaPackageId(getExternalIdOrElseInternal(ctx, pkg.getOtaPackageId()));
                        pkg.setGroupId(getExternalIdOrElseInternal(ctx, pkg.getGroupId()));
                    }).toList();
            if (!packages.isEmpty()) {
                exportData.setGroupOtaPackages(packages);
            }
        }
        replaceUuidsRecursively(ctx, JacksonUtil.getSafely(exportData.getEntity().getConfiguration(), "actions"), Collections.emptySet(), CONFIG_PROCESSED_FIELDS_PATTERN);
    }

    @Override
    protected void setRelatedEntities(EntitiesExportCtx<?> ctx, EntityGroup entityGroup, EntityGroupExportData exportData) {
        if (entityGroup.getOwnerId().getEntityType() == EntityType.CUSTOMER) {
            entityGroup.setOwnerId(getExternalIdOrElseInternal(ctx, entityGroup.getOwnerId()));
        }
    }

    @Override
    public Set<EntityType> getSupportedEntityTypes() {
        return Set.of(EntityType.ENTITY_GROUP);
    }

    private List<UUID> collectMemberIds(EntitiesExportCtx<?> ctx, EntityGroup entityGroup) {
        List<UUID> memberIds = new ArrayList<>();
        PageLink pageLink = new PageLink(1000);
        PageData<EntityId> page;
        do {
            page = entityGroupService.findEntityIds(ctx.getTenantId(), entityGroup.getType(), entityGroup.getId(), pageLink);
            for (EntityId memberId : page.getData()) {
                EntityId externalId = getExternalIdOrElseInternal(ctx, memberId);
                memberIds.add(externalId.getId());
            }
            pageLink = pageLink.nextPageLink();
        } while (page.hasNext());
        return memberIds;
    }

}
