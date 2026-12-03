// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.stats;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.query.EntityCountQuery;
import com.sconnect.server.common.data.query.EntityDataQuery;

@Service
@ConditionalOnMissingBean(value = EdgeQueryStatsService.class, ignored = DummyEdgeQueryStatsService.class)
public class DummyEdgeQueryStatsService implements EdgeQueryStatsService {

    @Override
    public void reportAdded(ObjectType objectType) {}

    @Override
    public void reportRemoved(ObjectType objectType) {}

    @Override
    public void reportEntityDataQuery(TenantId tenantId, EntityDataQuery query, long timingNanos) {}

    @Override
    public void reportEntityCountQuery(TenantId tenantId, EntityCountQuery query, long timingNanos) {}

    @Override
    public void reportEdgeQueryDataQuery(TenantId tenantId, EntityDataQuery query, long timingNanos) {}

    @Override
    public void reportEdgeQueryCountQuery(TenantId tenantId, EntityCountQuery query, long timingNanos) {}

    @Override
    public void reportStringCompressed() {}

    @Override
    public void reportStringUncompressed() {}

}
