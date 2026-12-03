// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.telemetry;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.kv.Aggregation;
import com.sconnect.server.common.data.kv.BaseReadTsKvQuery;
import com.sconnect.server.common.data.kv.IntervalType;
import com.sconnect.server.common.data.kv.ReadTsKvQueryResult;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.List;

public interface ScTelemetryService {

    ListenableFuture<List<TsKvEntry>> getTimeseries(EntityId entityId,
                                                   List<String> keys,
                                                   Long startTs,
                                                   Long endTs,
                                                   IntervalType intervalType,
                                                   Long interval,
                                                   String timeZone,
                                                   Integer limit,
                                                   Aggregation agg,
                                                   String orderBy,
                                                   Boolean useStrictDataTypes,
                                                   SecurityUser currentUser) throws SconnectException;

    ListenableFuture<List<ReadTsKvQueryResult>> getTimeseriesByReadQueries(EntityId entityId,
                                                                           List<BaseReadTsKvQuery> queries,
                                                                           SecurityUser currentUser);
}
