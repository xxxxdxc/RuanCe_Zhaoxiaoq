// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.actors.calculatedField.CalculatedFieldTelemetryMsg;
import com.sconnect.server.common.data.cf.configuration.Argument;
import com.sconnect.server.common.data.cf.configuration.aggregation.AggMetric;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.service.cf.ctx.CalculatedFieldEntityCtxId;
import com.sconnect.server.service.cf.ctx.state.ArgumentEntry;
import com.sconnect.server.service.cf.ctx.state.CalculatedFieldCtx;
import com.sconnect.server.service.cf.ctx.state.aggregation.single.AggIntervalEntry;
import com.sconnect.server.service.cf.ctx.state.propagation.PropagationArgumentEntry;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface CalculatedFieldProcessingService {

    ListenableFuture<Map<String, ArgumentEntry>> fetchArguments(CalculatedFieldCtx ctx, EntityId entityId);

    Map<String, ArgumentEntry> fetchDynamicArgsFromDb(CalculatedFieldCtx ctx, EntityId entityId);

    Optional<PropagationArgumentEntry> fetchPropagationArgumentFromDb(CalculatedFieldCtx ctx, EntityId entityId);

    List<EntityId> fetchRelatedEntities(CalculatedFieldCtx ctx, EntityId entityId);

    Map<String, ArgumentEntry> fetchArgsFromDb(TenantId tenantId, EntityId entityId, Map<String, Argument> arguments);

    void processResult(TenantId tenantId, EntityId entityId, String cfName, CalculatedFieldResult result, List<CalculatedFieldId> cfIds, ScCallback callback);

    ArgumentEntry fetchMetricDuringInterval(TenantId tenantId, EntityId entityId, String argKey, AggMetric metric, AggIntervalEntry interval);

    void pushMsgToLinks(CalculatedFieldTelemetryMsg msg, List<CalculatedFieldEntityCtxId> linkedCalculatedFields, ScCallback callback);

}
