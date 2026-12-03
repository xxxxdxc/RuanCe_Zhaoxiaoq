// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.queue;

import com.sconnect.server.common.data.id.QueueStatsId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.queue.QueueStats;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.TenantEntityDao;

import java.util.List;

public interface QueueStatsDao extends Dao<QueueStats>, TenantEntityDao<QueueStats> {

    QueueStats findByTenantIdQueueNameAndServiceId(TenantId tenantId, String queueName, String serviceId);

    void deleteByTenantId(TenantId tenantId);

    List<QueueStats> findByIds(TenantId tenantId, List<QueueStatsId> queueStatsIds);

}