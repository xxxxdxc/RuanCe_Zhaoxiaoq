// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.ttl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.queue.discovery.PartitionService;


@Slf4j
@RequiredArgsConstructor
public abstract class AbstractCleanUpService {

    private final PartitionService partitionService;

    protected boolean isSystemTenantPartitionMine() {
        return partitionService.isSystemTenantPartitionMine(ServiceType.SC_CORE);
    }

    protected boolean isTenantPartitionMine(TenantId tenantId) {
        return partitionService.resolve(ServiceType.SC_CORE, tenantId, tenantId).isMyPartition();
    }

}
