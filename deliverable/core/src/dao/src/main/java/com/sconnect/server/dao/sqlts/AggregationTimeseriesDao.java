// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sqlts;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.ReadTsKvQuery;
import com.sconnect.server.common.data.kv.ReadTsKvQueryResult;

public interface AggregationTimeseriesDao {

    ListenableFuture<ReadTsKvQueryResult> findAllAsync(TenantId tenantId, EntityId entityId, ReadTsKvQuery query);
}