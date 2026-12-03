// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.housekeeper.processor;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.housekeeper.EntitiesCleanupHousekeeperTask;
import com.sconnect.server.common.data.housekeeper.EntitiesDeletionHousekeeperTask;
import com.sconnect.server.common.data.housekeeper.HousekeeperTaskType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.entity.EntityDaoRegistry;
import com.sconnect.server.dao.tenant.TenantProfileService;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.sconnect.server.common.data.EntityType.BLOB_ENTITY;
import static com.sconnect.server.common.data.EntityType.REPORT;

@Component
@RequiredArgsConstructor
@Slf4j
public class EntitiesCleanupTaskProcessor extends HousekeeperTaskProcessor<EntitiesCleanupHousekeeperTask> {

    private final EntityType[] typesWithTtl = {BLOB_ENTITY, REPORT};

    private final EntityDaoRegistry entityDaoRegistry;
    private final TenantProfileService tenantProfileService;
    @Value("${queue.core.housekeeper.entities-cleanup-frequency:3600}")
    private long frequency;
    private ScheduledExecutorService executor;

    @PostConstruct
    public void init() {
        executor = SconnectExecutors.newSingleThreadScheduledExecutor("housekeeper-scheduler-" + getTaskType().name());
        for (EntityType entityType : typesWithTtl) {
            executor.scheduleAtFixedRate(() ->
                    housekeeperClient.submitTask(new EntitiesCleanupHousekeeperTask(entityType)), frequency, frequency, TimeUnit.SECONDS);
        }
    }

    @Override
    public void process(EntitiesCleanupHousekeeperTask task) throws Exception {
        EntityType entityType = task.getEntityType();
        Dao<?> entityDao = entityDaoRegistry.getDao(entityType);
        PageDataIterable<TenantProfile> profilesIterator =
                new PageDataIterable<>(page -> tenantProfileService.findTenantProfiles(TenantId.SYS_TENANT_ID, page), 128);
        for (TenantProfile tenantProfile : profilesIterator) {
            long ttl = getTtl(tenantProfile, entityType);
            if (ttl > 0) {
                process(tenantProfile.getUuidId(), entityType, entityDao, ttl);
            }
        }
    }

    private void process(UUID tenantProfileId, EntityType entityType, Dao<?> entityDao, long ttl) {
        UUID last = null;
        while (true) {
            List<ScPair<UUID, UUID>> pairs = entityDao.findIdsByTenantProfileIdAndIdOffsetAndExpired(tenantProfileId, last, 128, ttl);

            if (pairs.isEmpty()) {
                break;
            }
            last = pairs.get(pairs.size() - 1).getSecond();

            pairs.stream()
                    .collect(Collectors.groupingBy(
                            pair -> TenantId.fromUUID(pair.getFirst()),
                            Collectors.mapping(ScPair::getSecond, Collectors.toList())))
                    .forEach((tenantId, entities) -> {
                        housekeeperClient.submitTask(new EntitiesDeletionHousekeeperTask(tenantId, entityType, entities));
                        log.debug("[{}] Submitted task for deleting {} {}s", tenantId, entities.size(), entityType.getNormalName().toLowerCase());
                    });
        }
    }

    @Override
    public HousekeeperTaskType getTaskType() {
        return HousekeeperTaskType.CLEANUP_ENTITIES;
    }

    @PreDestroy
    private void destroy() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    public long getTtl(TenantProfile tenantProfile, EntityType entityType) {
        var configuration = tenantProfile.getDefaultProfileConfiguration();
        var ttlDays = switch (entityType) {
            case BLOB_ENTITY -> configuration.getBlobEntityTtlDays();
            case REPORT -> configuration.getReportTtlDays();
            default -> 0;
        };
        return TimeUnit.DAYS.toMillis(ttlDays);
    }

}
