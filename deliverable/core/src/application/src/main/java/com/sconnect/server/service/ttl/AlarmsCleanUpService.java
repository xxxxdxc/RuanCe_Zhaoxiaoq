// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.ttl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.alarm.AlarmRef;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.housekeeper.HousekeeperTask;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.tenant.profile.DefaultTenantProfileConfiguration;
import com.sconnect.server.common.msg.housekeeper.HousekeeperClient;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.dao.alarm.AlarmDao;
import com.sconnect.server.dao.alarm.AlarmService;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.action.EntityActionService;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@ScCoreComponent
@Service
@Slf4j
@RequiredArgsConstructor
public class AlarmsCleanUpService {

    @Value("${sql.ttl.alarms.removal_batch_size}")
    private Integer removalBatchSize;

    private final TenantService tenantService;
    private final AlarmDao alarmDao;
    private final AlarmService alarmService;
    private final EntityActionService entityActionService;
    private final PartitionService partitionService;
    private final ScTenantProfileCache tenantProfileCache;
    private final Optional<HousekeeperClient> housekeeperClient;

    @Scheduled(initialDelayString = "#{T(org.apache.commons.lang3.RandomUtils).nextLong(0, ${sql.ttl.alarms.checking_interval})}", fixedDelayString = "${sql.ttl.alarms.checking_interval}")
    public void cleanUp() {
        PageDataIterable<TenantId> tenants = new PageDataIterable<>(tenantService::findTenantsIds, 10_000);
        for (TenantId tenantId : tenants) {
            try {
                cleanUp(tenantId);
            } catch (Exception e) {
                getLogger().warn("Failed to clean up alarms by ttl for tenant {}", tenantId, e);
            }
        }
    }

    private void cleanUp(TenantId tenantId) {
        if (!partitionService.resolve(ServiceType.SC_CORE, tenantId, tenantId).isMyPartition()) {
            return;
        }

        Optional<DefaultTenantProfileConfiguration> tenantProfileConfiguration = tenantProfileCache.get(tenantId).getProfileConfiguration();
        if (tenantProfileConfiguration.isEmpty() || tenantProfileConfiguration.get().getAlarmsTtlDays() == 0) {
            return;
        }

        long ttl = TimeUnit.DAYS.toMillis(tenantProfileConfiguration.get().getAlarmsTtlDays());
        long expirationTime = System.currentTimeMillis() - ttl;

        PageLink removalBatchRequest = new PageLink(removalBatchSize, 0);
        long totalRemoved = 0;
        Set<String> typesToRemove = new HashSet<>();
        while (true) {
            PageData<AlarmRef> toRemove = alarmDao.findExpiredAlarmRefsByTenantId(expirationTime, tenantId, removalBatchRequest);
            List<UUID> removedAlarmIds = new ArrayList<>();
            for (AlarmRef expired : toRemove.getData()) {
                // Delete by (originator_id, id) so each removal routes to the single owning shard instead of a
                // cross-shard lookup-by-id on the originator-sharded alarm table. The scan returns only the
                // (alarmId, originator) pair; delAlarm loads the full row once on that shard for the delete event.
                Alarm alarm = alarmService.delAlarm(tenantId, expired.originator(), expired.alarmId(), false).getAlarm();
                if (alarm != null) {
                    entityActionService.pushEntityActionToRuleEngine(alarm.getOriginator(), alarm, tenantId, null, ActionType.ALARM_DELETE, null);
                    totalRemoved++;
                    typesToRemove.add(alarm.getType());
                    removedAlarmIds.add(alarm.getId().getId());
                }
            }
            // One batched alarm-comment cleanup task per removal batch instead of one per alarm (delAlarm above deletes
            // with the bulk flag, so it does not enqueue a per-alarm comment task).
            if (!removedAlarmIds.isEmpty()) {
                housekeeperClient.ifPresent(client -> client.submitTask(HousekeeperTask.deleteAlarmComments(tenantId, tenantId, removedAlarmIds)));
            }
            if (!toRemove.hasNext()) {
                break;
            }
        }

        alarmService.delAlarmTypes(tenantId, typesToRemove);

        if (totalRemoved > 0) {
            getLogger().info("Removed {} outdated alarm(s) for tenant {} older than {}", totalRemoved, tenantId, new Date(expirationTime));
        }
    }

    // wrapper for tests to spy on static logger
    Logger getLogger() {
        return log;
    }

}
