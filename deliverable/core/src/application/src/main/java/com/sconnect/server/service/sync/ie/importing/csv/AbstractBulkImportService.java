// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.sync.ie.importing.csv;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.FutureCallback;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import jakarta.annotation.Nullable;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Data;
import lombok.SneakyThrows;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import com.sconnect.common.util.DonAsynchron;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.ScBiFunction;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.rule.engine.api.AttributesSaveRequest;
import com.sconnect.rule.engine.api.TimeseriesSaveRequest;
import com.sconnect.server.common.adaptor.JsonConverter;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.HasAdditionalInfo;
import com.sconnect.server.common.data.HasVersion;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.TenantEntity;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.HasId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UUIDBased;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.kv.BasicTsKvEntry;
import com.sconnect.server.common.data.kv.DataType;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.sync.ie.importing.csv.BulkImportColumnType;
import com.sconnect.server.common.data.sync.ie.importing.csv.BulkImportRequest;
import com.sconnect.server.common.data.sync.ie.importing.csv.BulkImportResult;
import com.sconnect.server.common.data.tenant.profile.DefaultTenantProfileConfiguration;
import com.sconnect.server.common.data.util.TypeCastUtil;
import com.sconnect.server.controller.BaseController;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.report.util.CsvUtils;
import com.sconnect.server.service.action.EntityActionService;
import com.sconnect.server.service.security.AccessValidator;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.permission.AccessControlService;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public abstract class AbstractBulkImportService<E extends HasId<? extends EntityId> & TenantEntity> {
    @Autowired
    private TelemetrySubscriptionService tsSubscriptionService;
    @Autowired
    private ScTenantProfileCache tenantProfileCache;
    @Autowired
    private AccessControlService accessControlService;
    @Autowired
    private AccessValidator accessValidator;
    @Autowired
    private EntityActionService entityActionService;

    private ExecutorService executor;

    @PostConstruct
    private void initExecutor() {
        executor = SconnectExecutors.newLimitedTasksExecutor(Runtime.getRuntime().availableProcessors(), 150_000, "bulk-import");
    }

    public final BulkImportResult<E> processBulkImport(BulkImportRequest request, SecurityUser user, BiConsumer<E, ScBiFunction<E, EntityGroup, E>> entityGroupAssigner) throws Exception {
        List<EntityData> entitiesData = parseData(request);

        BulkImportResult<E> result = new BulkImportResult<>();
        CountDownLatch completionLatch = new CountDownLatch(entitiesData.size());

        SecurityContext securityContext = SecurityContextHolder.getContext();

        entitiesData.forEach(entityData -> DonAsynchron.submit(() -> {
                    SecurityContextHolder.setContext(securityContext);

                    ImportedEntityInfo<E> importedEntityInfo = new ImportedEntityInfo<>();
                    E entity = findOrCreateEntity(user.getTenantId(), entityData.getFields().get(BulkImportColumnType.NAME));
                    if (entity.getId() != null) {
                        importedEntityInfo.setOldEntity((E) entity.getClass().getConstructor(entity.getClass()).newInstance(entity));
                        importedEntityInfo.setUpdated(true);
                        if (entity instanceof HasVersion versionedEntity) {
                            versionedEntity.setVersion(null); // to overwrite the entity regardless of concurrent changes
                        }
                    } else {
                        setOwners(entity, user.getTenantId(), request.getCustomerId() != null ? request.getCustomerId() : user.getCustomerId());
                    }

                    setEntityFields(entity, entityData.getFields());
                    accessControlService.checkPermission(user, Resource.resourceFromEntityType(getEntityType()), Operation.WRITE, entity.getId(), entity);

                    ScBiFunction<E, EntityGroup, E> savingFunction = (e, entityGroup) -> {
                        E savedEntity = saveEntity(user, entity, entityGroup, entityData.getFields());
                        importedEntityInfo.setEntity(savedEntity);
                        return savedEntity;
                    };

                    if (entityGroupAssigner != null) {
                        entityGroupAssigner.accept(entity, savingFunction);
                    } else {
                        savingFunction.apply(entity, null);
                    }

                    E savedEntity = importedEntityInfo.getEntity();
                    if (request.getMapping().getUpdate() || !importedEntityInfo.isUpdated()) {
                        saveKvs(user, savedEntity, entityData.getKvs());
                    }
                    return importedEntityInfo;
                },
                importedEntityInfo -> {
                    if (importedEntityInfo.isUpdated()) {
                        result.getUpdated().incrementAndGet();
                    } else {
                        result.getCreated().incrementAndGet();
                    }
                    completionLatch.countDown();
                },
                throwable -> {
                    result.getErrors().incrementAndGet();
                    result.getErrorsList().add(String.format("Line %d: %s", entityData.getLineNumber(), ExceptionUtils.getRootCauseMessage(throwable)));
                    completionLatch.countDown();
                },
                executor));

        completionLatch.await();
        return result;
    }


    protected abstract E findOrCreateEntity(TenantId tenantId, String name);

    protected abstract void setOwners(E entity, TenantId tenantId, CustomerId customerId);

    protected abstract void setEntityFields(E entity, Map<BulkImportColumnType, String> fields);

    protected abstract E saveEntity(SecurityUser user, E entity, EntityGroup entityGroup, Map<BulkImportColumnType, String> fields);

    protected abstract EntityType getEntityType();

    protected ObjectNode getOrCreateAdditionalInfoObj(HasAdditionalInfo entity) {
        return entity.getAdditionalInfo() == null || entity.getAdditionalInfo().isNull() ?
                JacksonUtil.newObjectNode() : (ObjectNode) entity.getAdditionalInfo();
    }

    private void saveKvs(SecurityUser user, E entity, Map<BulkImportRequest.ColumnMapping, ParsedValue> data) {
        Arrays.stream(BulkImportColumnType.values())
                .filter(BulkImportColumnType::isKv)
                .map(kvType -> {
                    JsonObject kvs = new JsonObject();
                    data.entrySet().stream()
                            .filter(dataEntry -> dataEntry.getKey().getType() == kvType &&
                                    StringUtils.isNotEmpty(dataEntry.getKey().getKey()))
                            .forEach(dataEntry -> {
                                ParsedValue value = dataEntry.getValue();
                                JsonElement kvValue = (value.getDataType() == DataType.JSON)
                                        ? (JsonElement) value.getValue()
                                        : value.toJsonPrimitive();
                                kvs.add(dataEntry.getKey().getKey(), kvValue);
                            });
                    return Map.entry(kvType, kvs);
                })
                .filter(kvsEntry -> !kvsEntry.getValue().entrySet().isEmpty())
                .forEach(kvsEntry -> {
                    BulkImportColumnType kvType = kvsEntry.getKey();
                    if (kvType == BulkImportColumnType.SHARED_ATTRIBUTE || kvType == BulkImportColumnType.SERVER_ATTRIBUTE) {
                        saveAttributes(user, entity, kvsEntry, kvType);
                    } else {
                        saveTelemetry(user, entity, kvsEntry);
                    }
                });
    }

    @SneakyThrows
    private void saveTelemetry(SecurityUser user, E entity, Map.Entry<BulkImportColumnType, JsonObject> kvsEntry) {
        List<TsKvEntry> timeseries = JsonConverter.convertToTelemetry(kvsEntry.getValue(), System.currentTimeMillis())
                .entrySet().stream()
                .flatMap(entry -> entry.getValue().stream().map(kvEntry -> new BasicTsKvEntry(entry.getKey(), kvEntry)))
                .collect(Collectors.toList());

        accessValidator.validateEntityAndCallback(user, Operation.WRITE_TELEMETRY, entity.getId(), (result, tenantId, entityId) -> {
            TenantProfile tenantProfile = tenantProfileCache.get(tenantId);
            long tenantTtl = TimeUnit.DAYS.toSeconds(((DefaultTenantProfileConfiguration) tenantProfile.getProfileData().getConfiguration()).getDefaultStorageTtlDays());
            tsSubscriptionService.saveTimeseries(TimeseriesSaveRequest.builder()
                    .tenantId(tenantId)
                    .customerId(user.getCustomerId())
                    .entityId(entityId)
                    .entries(timeseries)
                    .ttl(tenantTtl)
                    .callback(new FutureCallback<>() {
                        @Override
                        public void onSuccess(@Nullable Void tmp) {
                            entityActionService.logEntityAction(user, (UUIDBased & EntityId) entityId, null, null,
                                    ActionType.TIMESERIES_UPDATED, null, timeseries);
                        }

                        @Override
                        public void onFailure(Throwable t) {
                            entityActionService.logEntityAction(user, (UUIDBased & EntityId) entityId, null, null,
                                    ActionType.TIMESERIES_UPDATED, BaseController.toException(t), timeseries);
                            throw new RuntimeException(t);
                        }
                    })
                    .build());
        });
    }

    @SneakyThrows
    private void saveAttributes(SecurityUser user, E entity, Map.Entry<BulkImportColumnType, JsonObject> kvsEntry, BulkImportColumnType kvType) {
        String scope = kvType.getKey();
        List<AttributeKvEntry> attributes = JsonConverter.convertToAttributes(kvsEntry.getValue());

        accessValidator.validateEntityAndCallback(user, Operation.WRITE_ATTRIBUTES, entity.getId(), (result, tenantId, entityId) -> {
            tsSubscriptionService.saveAttributes(AttributesSaveRequest.builder()
                    .tenantId(tenantId)
                    .entityId(entityId)
                    .scope(AttributeScope.valueOf(scope))
                    .entries(attributes)
                    .callback(new FutureCallback<>() {
                        @Override
                        public void onSuccess(Void unused) {
                            entityActionService.logEntityAction(user, (UUIDBased & EntityId) entityId, null,
                                    null, ActionType.ATTRIBUTES_UPDATED, null, AttributeScope.valueOf(scope), attributes);
                        }

                        @Override
                        public void onFailure(Throwable throwable) {
                            entityActionService.logEntityAction(user, (UUIDBased & EntityId) entityId, null,
                                    null, ActionType.ATTRIBUTES_UPDATED, BaseController.toException(throwable),
                                    AttributeScope.valueOf(scope), attributes);
                            throw new RuntimeException(throwable);
                        }
                    })
                    .build());
        });
    }

    private List<EntityData> parseData(BulkImportRequest request) throws Exception {
        List<List<String>> records = CsvUtils.parseCsv(request.getFile(), request.getMapping().getDelimiter());
        AtomicInteger linesCounter = new AtomicInteger(0);

        if (request.getMapping().getHeader()) {
            records.remove(0);
            linesCounter.incrementAndGet();
        }

        List<BulkImportRequest.ColumnMapping> columnsMappings = request.getMapping().getColumns();
        return records.stream()
                .map(record -> {
                    EntityData entityData = new EntityData();
                    Stream.iterate(0, i -> i < record.size(), i -> i + 1)
                            .map(i -> Map.entry(columnsMappings.get(i), record.get(i)))
                            .filter(entry -> StringUtils.isNotEmpty(entry.getValue()))
                            .forEach(entry -> {
                                if (!entry.getKey().getType().isKv()) {
                                    entityData.getFields().put(entry.getKey().getType(), entry.getValue());
                                } else {
                                    Pair<DataType, Object> castResult = TypeCastUtil.castValue(entry.getValue());
                                    entityData.getKvs().put(entry.getKey(), new ParsedValue(castResult.getValue(), castResult.getKey()));
                                }
                            });
                    entityData.setLineNumber(linesCounter.incrementAndGet());
                    return entityData;
                })
                .collect(Collectors.toList());
    }

    @PreDestroy
    private void shutdownExecutor() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    @Data
    protected static class EntityData {
        private final Map<BulkImportColumnType, String> fields = new LinkedHashMap<>();
        private final Map<BulkImportRequest.ColumnMapping, ParsedValue> kvs = new LinkedHashMap<>();
        private int lineNumber;

    }

    @Data
    protected static class ParsedValue {
        private final Object value;
        private final DataType dataType;

        public JsonPrimitive toJsonPrimitive() {
            return switch (dataType) {
                case STRING -> new JsonPrimitive((String) value);
                case LONG -> new JsonPrimitive((Long) value);
                case DOUBLE -> new JsonPrimitive((Double) value);
                case BOOLEAN -> new JsonPrimitive((Boolean) value);
                default -> null;
            };
        }

        public String stringValue() {
            return value.toString();
        }

    }

}
