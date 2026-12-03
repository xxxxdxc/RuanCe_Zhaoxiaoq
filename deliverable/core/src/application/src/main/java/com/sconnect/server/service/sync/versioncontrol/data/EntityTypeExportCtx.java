// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.sync.versioncontrol.data;

import lombok.AccessLevel;
import lombok.Getter;
import org.apache.commons.lang3.ObjectUtils;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.sync.ie.EntityExportSettings;
import com.sconnect.server.common.data.sync.versioncontrol.request.create.EntityTypeVersionCreateConfig;
import com.sconnect.server.common.data.sync.versioncontrol.request.create.SyncStrategy;
import com.sconnect.server.common.data.sync.versioncontrol.request.create.VersionCreateRequest;

import java.util.LinkedList;
import java.util.Queue;

public class EntityTypeExportCtx extends EntitiesExportCtx<VersionCreateRequest> {

    @Getter
    private final EntityType entityType;
    @Getter
    private final boolean overwrite;
    @Getter
    private final EntityExportSettings settings;
    @Getter(value = AccessLevel.PRIVATE)
    private final Queue<EntityTypeExportTask> tasks;

    public EntityTypeExportCtx(EntitiesExportCtx<?> parent, EntityTypeVersionCreateConfig config, SyncStrategy defaultSyncStrategy, EntityType entityType) {
        super(parent);
        this.entityType = entityType;
        this.settings = EntityExportSettings.builder()
                .exportRelations(config.isSaveRelations())
                .exportAttributes(config.isSaveAttributes())
                .exportCredentials(config.isSaveCredentials())
                .exportCalculatedFields(config.isSaveCalculatedFields())
                .exportGroupEntities(config.isSaveGroupEntities())
                .exportPermissions(config.isSavePermissions())
                .build();
        this.overwrite = ObjectUtils.defaultIfNull(config.getSyncStrategy(), defaultSyncStrategy) == SyncStrategy.OVERWRITE;
        this.tasks = new LinkedList<>();
    }

    public void addTask(EntityTypeExportTask task) {
        tasks.add(task);
    }

    public EntityTypeExportTask pollTask() {
        return tasks.poll();
    }

}
