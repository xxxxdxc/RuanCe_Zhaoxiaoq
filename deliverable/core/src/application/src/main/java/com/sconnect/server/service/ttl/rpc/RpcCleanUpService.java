// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ttl.rpc;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.common.data.tenant.profile.DefaultTenantProfileConfiguration;
import com.sconnect.server.dao.rpc.RpcDao;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ttl.AbstractCleanUpService;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@ScCoreComponent
@ConditionalOnExpression("${sql.ttl.rpc.enabled:true}")
public class RpcCleanUpService extends AbstractCleanUpService {

    @Value("${sql.ttl.rpc.removal_batch_size:10000}")
    private int removalBatchSize;

    private final RpcDao rpcDao;
    private final TenantService tenantService;
    private final ScTenantProfileCache tenantProfileCache;

    public RpcCleanUpService(TenantService tenantService, PartitionService partitionService, ScTenantProfileCache tenantProfileCache, RpcDao rpcDao) {
        super(partitionService);
        this.tenantService = tenantService;
        this.tenantProfileCache = tenantProfileCache;
        this.rpcDao = rpcDao;
    }

    @Scheduled(initialDelayString = "#{T(org.apache.commons.lang3.RandomUtils).nextLong(0, ${sql.ttl.rpc.checking_interval})}", fixedDelayString = "${sql.ttl.rpc.checking_interval}")
    public void cleanUp() {
        PageDataIterable<TenantId> tenants = new PageDataIterable<>(tenantService::findTenantsIds, 10_000);
        for (TenantId tenantId : tenants) {
            try {
                if (!isTenantPartitionMine(tenantId)) {
                    continue;
                }

                Optional<DefaultTenantProfileConfiguration> tenantProfileConfiguration = tenantProfileCache.get(tenantId).getProfileConfiguration();
                if (tenantProfileConfiguration.isEmpty() || tenantProfileConfiguration.get().getRpcTtlDays() == 0) {
                    continue;
                }

                long ttl = TimeUnit.DAYS.toMillis(tenantProfileConfiguration.get().getRpcTtlDays());
                long expirationTime = System.currentTimeMillis() - ttl;

                int totalRemoved = cleanUpByTenant(tenantId, expirationTime);

                if (totalRemoved > 0) {
                    log.info("Removed {} outdated rpc(s) for tenant {} older than {}", totalRemoved, tenantId, Instant.ofEpochMilli(expirationTime));
                }
            } catch (Exception e) {
                log.warn("Failed to clean up rpc by ttl for tenant {}", tenantId, e);
            }
        }
    }

    private int cleanUpByTenant(TenantId tenantId, long expirationTime) {
        int totalRemoved = 0;
        int batchRemoved;

        do {
            batchRemoved = rpcDao.deleteOutdatedRpcByTenantIdBatch(tenantId, expirationTime, removalBatchSize);
            totalRemoved += batchRemoved;

            if (batchRemoved > 0) {
                log.trace("Removed {} rpc in batch for tenant {}", batchRemoved, tenantId);
            }
        } while (batchRemoved >= removalBatchSize);

        return totalRemoved;
    }

}
