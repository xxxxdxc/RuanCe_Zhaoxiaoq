// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.stats;

import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.query.EntityCountQuery;
import com.sconnect.server.common.data.query.EntityDataQuery;

public interface EdgeQueryStatsService {

    void reportAdded(ObjectType objectType);

    void reportRemoved(ObjectType objectType);

    void reportEntityDataQuery(TenantId tenantId, EntityDataQuery query, long timingNanos);

    void reportEntityCountQuery(TenantId tenantId, EntityCountQuery query, long timingNanos);

    void reportEdgeQueryDataQuery(TenantId tenantId, EntityDataQuery query, long timingNanos);

    void reportEdgeQueryCountQuery(TenantId tenantId, EntityCountQuery query, long timingNanos);

    void reportStringCompressed();

    void reportStringUncompressed();

}
