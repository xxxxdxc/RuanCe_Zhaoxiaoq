// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.state;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.queue.discovery.HashPartitionService;
import com.sconnect.server.queue.edgequery.EdgeQueryConfig;
import com.sconnect.server.queue.edgequery.EdgeQueryConfig.EdgeQueryPartitioningStrategy;

@Service
@RequiredArgsConstructor
public class EdgeQueryPartitionService {

    private final HashPartitionService hashPartitionService;
    private final EdgeQueryConfig edgeQueryConfig;

    public Integer resolvePartition(TenantId tenantId, Object key) {
        if (edgeQueryConfig.getPartitioningStrategy() == EdgeQueryPartitioningStrategy.TENANT) {
            return hashPartitionService.resolvePartitionIndex(tenantId.getId(), edgeQueryConfig.getPartitions());
        } else {
            if (key == null) {
                throw new IllegalArgumentException("Partitioning key is missing but partitioning strategy is not TENANT");
            }
            return hashPartitionService.resolvePartitionIndex(key.toString(), edgeQueryConfig.getPartitions());
        }
    }

}
