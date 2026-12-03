// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.cf;

import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.actors.calculatedField.CalculatedFieldTelemetryMsg;
import com.sconnect.server.actors.calculatedField.MultipleScCallback;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.cf.CalculatedFieldType;
import com.sconnect.server.common.data.cf.configuration.Argument;
import com.sconnect.server.common.data.cf.configuration.aggregation.AggMetric;
import com.sconnect.server.common.data.cf.configuration.aggregation.RelatedEntitiesAggregationCalculatedFieldConfiguration;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.relation.RelationService;
import com.sconnect.server.dao.timeseries.TimeseriesService;
import com.sconnect.server.dao.usagerecord.ApiLimitService;
import com.sconnect.server.gen.transport.TransportProtos.CalculatedFieldLinkedTelemetryMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.CalculatedFieldLinkedTelemetryMsgProto.Builder;
import com.sconnect.server.gen.transport.TransportProtos.CalculatedFieldTelemetryMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldNotificationMsg;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.util.ScRuleEngineComponent;
import com.sconnect.server.service.cf.ctx.CalculatedFieldEntityCtxId;
import com.sconnect.server.service.cf.ctx.state.ArgumentEntry;
import com.sconnect.server.service.cf.ctx.state.CalculatedFieldCtx;
import com.sconnect.server.service.cf.ctx.state.aggregation.single.AggIntervalEntry;
import com.sconnect.server.service.cf.ctx.state.propagation.PropagationArgumentEntry;
import com.sconnect.server.service.security.permission.OwnersCacheService;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

import static com.sconnect.server.common.data.cf.configuration.PropagationCalculatedFieldConfiguration.PROPAGATION_CONFIG_ARGUMENT;
import static com.sconnect.server.utils.CalculatedFieldUtils.toProto;

@Service
@Slf4j
public class DefaultCalculatedFieldProcessingService extends AbstractCalculatedFieldProcessingService implements CalculatedFieldProcessingService {

    private final PartitionService partitionService;

    public DefaultCalculatedFieldProcessingService(AttributesService attributesService,
                                                   TimeseriesService timeseriesService,
                                                   ApiLimitService apiLimitService,
                                                   RelationService relationService,
                                                   OwnersCacheService ownerService,
                                                   ScClusterService clusterService,
                                                   TelemetrySubscriptionService tsSubService,
                                                   PartitionService partitionService) {
        super(attributesService, timeseriesService, tsSubService, apiLimitService, relationService, ownerService, clusterService);
        this.partitionService = partitionService;
    }

    @Override
    protected String getExecutorNamePrefix() {
        return "calculated-field-callback";
    }

    @Override
    public ListenableFuture<Map<String, ArgumentEntry>> fetchArguments(CalculatedFieldCtx ctx, EntityId entityId) {
        return super.fetchArguments(ctx, entityId, System.currentTimeMillis());
    }

    @Override
    public Map<String, ArgumentEntry> fetchDynamicArgsFromDb(CalculatedFieldCtx ctx, EntityId entityId) {
        return ctx.getCfType() == CalculatedFieldType.GEOFENCING ?
                resolveArgumentFutures(fetchGeofencingCalculatedFieldArguments(ctx, entityId, true, System.currentTimeMillis())) :
                Collections.emptyMap();
    }

    @Override
    public Optional<PropagationArgumentEntry> fetchPropagationArgumentFromDb(CalculatedFieldCtx ctx, EntityId entityId) {
        if (ctx.getCfType() != CalculatedFieldType.PROPAGATION) {
            return Optional.empty();
        }
        return Optional.of((PropagationArgumentEntry)
                resolveArgumentValue(PROPAGATION_CONFIG_ARGUMENT, fetchPropagationCalculatedFieldArgument(ctx, entityId)));
    }

    @Override
    public List<EntityId> fetchRelatedEntities(CalculatedFieldCtx ctx, EntityId entityId) {
        try {
            if (ctx.getCalculatedField().getConfiguration() instanceof RelatedEntitiesAggregationCalculatedFieldConfiguration config) {
                return resolveRelatedEntities(ctx.getTenantId(), entityId, config.getRelation()).get();
            }
            return Collections.emptyList();
        } catch (ExecutionException | InterruptedException e) {
            Throwable cause = e.getCause();
            throw new RuntimeException("Failed to fetch related entities for entity [" + entityId + "]: " + cause.getMessage(), cause);
        }
    }

    @Override
    public Map<String, ArgumentEntry> fetchArgsFromDb(TenantId tenantId, EntityId entityId, Map<String, Argument> arguments) {
        Map<String, ListenableFuture<ArgumentEntry>> argFutures = new HashMap<>();
        for (var entry : arguments.entrySet()) {
            if (entry.getValue().hasRelationQuerySource()) {
                continue;
            }
            var argEntityId = resolveEntityId(tenantId, entityId, entry.getValue());
            var argValueFuture = fetchArgumentValue(tenantId, argEntityId, entry.getValue(), System.currentTimeMillis());
            argFutures.put(entry.getKey(), argValueFuture);
        }
        return resolveArgumentFutures(argFutures);
    }

    @Override
    public ArgumentEntry fetchMetricDuringInterval(TenantId tenantId, EntityId entityId, String argKey, AggMetric metric, AggIntervalEntry interval) {
        return super.fetchMetricDuringInterval(tenantId, entityId, argKey, metric, interval);
    }

    @Override
    public void processResult(TenantId tenantId, EntityId entityId, String cfName, CalculatedFieldResult result, List<CalculatedFieldId> cfIds, ScCallback callback) {
        if (result instanceof AlarmCalculatedFieldResult) {
            sendMsgToRuleEngine(tenantId, entityId, callback, result.toScMsg(entityId, cfName, cfIds));
            return;
        }
        TelemetryCalculatedFieldResult telemetryResult = result instanceof TelemetryCalculatedFieldResult telemetryRes
                ? telemetryRes : ((PropagationCalculatedFieldResult) result).getResult();
        switch (telemetryResult.getOutputStrategy().getType()) {
            case IMMEDIATE -> processImmediately(tenantId, entityId, cfName, result, cfIds, callback);
            case RULE_CHAIN -> pushMsgToRuleEngine(tenantId, entityId, cfName, result, cfIds, callback);
        }
    }

    private void processImmediately(TenantId tenantId, EntityId entityId, String cfName, CalculatedFieldResult result, List<CalculatedFieldId> cfIds, ScCallback callback) {
        if (result instanceof TelemetryCalculatedFieldResult telemetryResult) {
            saveTelemetryResult(tenantId, entityId, cfName, telemetryResult, cfIds, callback);
            return;
        }
        if (result instanceof PropagationCalculatedFieldResult propagationResult) {
            handlePropagationResults(propagationResult, callback,
                    (entity, res, cb) -> saveTelemetryResult(tenantId, entity, cfName, res, cfIds, cb));
            return;
        }
        callback.onSuccess();
    }

    private void pushMsgToRuleEngine(TenantId tenantId, EntityId entityId, String cfName, CalculatedFieldResult result, List<CalculatedFieldId> cfIds, ScCallback callback) {
        if (result instanceof PropagationCalculatedFieldResult propagationResult) {
            handlePropagationResults(propagationResult, callback,
                    (entity, res, cb) -> sendMsgToRuleEngine(tenantId, entity, cb, res.toScMsg(entity, cfName, cfIds)));
            return;
        }

        sendMsgToRuleEngine(tenantId, entityId, callback, result.toScMsg(entityId, cfName, cfIds));
    }

    @Override
    public void pushMsgToLinks(CalculatedFieldTelemetryMsg msg, List<CalculatedFieldEntityCtxId> linkedCalculatedFields, ScCallback callback) {
        Map<TopicPartitionInfo, List<CalculatedFieldEntityCtxId>> unicasts = new HashMap<>();
        List<CalculatedFieldEntityCtxId> broadcasts = new ArrayList<>();
        for (CalculatedFieldEntityCtxId link : linkedCalculatedFields) {
            var linkEntityId = link.entityId();
            var linkEntityType = linkEntityId.getEntityType();
            // Let's assume number of entities in profile is N, and number of partitions is P. If N > P, we save by broadcasting to all partitions. Usually N >> P.
            boolean broadcast = EntityType.DEVICE_PROFILE.equals(linkEntityType) || EntityType.ASSET_PROFILE.equals(linkEntityType);
            if (broadcast) {
                broadcasts.add(link);
            } else {
                TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_RULE_ENGINE, DataConstants.CF_QUEUE_NAME, link.tenantId(), link.entityId());
                unicasts.computeIfAbsent(tpi, k -> new ArrayList<>()).add(link);
            }
        }
        MultipleScCallback linkCallback = new MultipleScCallback(2, callback);
        if (!broadcasts.isEmpty()) {
            broadcast(broadcasts, msg, linkCallback);
        } else {
            linkCallback.onSuccess();
        }
        if (!unicasts.isEmpty()) {
            unicast(unicasts, msg, linkCallback);
        } else {
            linkCallback.onSuccess();
        }
    }

    private void unicast(Map<TopicPartitionInfo, List<CalculatedFieldEntityCtxId>> unicasts, CalculatedFieldTelemetryMsg msg, MultipleScCallback mainCallback) {
        ScQueueCallback callback = new ScCallbackWrapper(new MultipleScCallback(unicasts.size(), mainCallback));
        unicasts.forEach((topicPartitionInfo, ctxIds) -> {
            CalculatedFieldLinkedTelemetryMsgProto linkedTelemetryMsgProto = buildLinkedTelemetryMsgProto(msg.getProto(), ctxIds);
            clusterService.pushMsgToCalculatedFields(topicPartitionInfo, UUID.randomUUID(),
                    ToCalculatedFieldMsg.newBuilder().setLinkedTelemetryMsg(linkedTelemetryMsgProto).build(), callback);
        });
    }

    private void broadcast(List<CalculatedFieldEntityCtxId> broadcasts, CalculatedFieldTelemetryMsg msg, MultipleScCallback mainCallback) {
        ScQueueCallback callback = new ScCallbackWrapper(mainCallback);
        CalculatedFieldLinkedTelemetryMsgProto linkedTelemetryMsgProto = buildLinkedTelemetryMsgProto(msg.getProto(), broadcasts);
        clusterService.broadcastToCalculatedFields(ToCalculatedFieldNotificationMsg.newBuilder().setLinkedTelemetryMsg(linkedTelemetryMsgProto).build(), callback);
    }

    private CalculatedFieldLinkedTelemetryMsgProto buildLinkedTelemetryMsgProto(CalculatedFieldTelemetryMsgProto telemetryProto, List<CalculatedFieldEntityCtxId> links) {
        Builder builder = CalculatedFieldLinkedTelemetryMsgProto.newBuilder();
        builder.setMsg(telemetryProto);
        for (CalculatedFieldEntityCtxId link : links) {
            builder.addLinks(toProto(link));
        }
        return builder.build();
    }

    private static class ScCallbackWrapper implements ScQueueCallback {
        private final ScCallback callback;

        public ScCallbackWrapper(ScCallback callback) {
            this.callback = callback;
        }

        @Override
        public void onSuccess(ScQueueMsgMetadata metadata) {
            callback.onSuccess();
        }

        @Override
        public void onFailure(Throwable t) {
            callback.onFailure(t);
        }

    }

}
