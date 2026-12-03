// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.housekeeper.processor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.housekeeper.EntitiesDeletionHousekeeperTask;
import com.sconnect.server.common.data.housekeeper.HousekeeperTaskType;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.entity.EntityDaoService;
import com.sconnect.server.dao.entity.EntityServiceRegistry;

import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class EntitiesDeletionTaskProcessor extends HousekeeperTaskProcessor<EntitiesDeletionHousekeeperTask> {

    private final EntityServiceRegistry entityServiceRegistry;

    @Override
    public void process(EntitiesDeletionHousekeeperTask task) throws Exception {
        EntityType entityType = task.getEntityType();
        TenantId tenantId = task.getTenantId();
        EntityDaoService entityService = entityServiceRegistry.getServiceByEntityType(entityType);

        for (UUID entityUuid : task.getEntities()) {
            EntityId entityId = EntityIdFactory.getByTypeAndUuid(entityType, entityUuid);
            entityService.deleteEntity(tenantId, entityId, true);
        }
        log.debug("[{}] Deleted {} {}s", tenantId, task.getEntities().size(), entityType.getNormalName().toLowerCase());
    }

    @Override
    public HousekeeperTaskType getTaskType() {
        return HousekeeperTaskType.DELETE_ENTITIES;
    }

}
