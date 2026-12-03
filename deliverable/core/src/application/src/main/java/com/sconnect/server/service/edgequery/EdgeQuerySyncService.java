// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edgequery;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.AttributeKv;
import com.sconnect.server.common.data.edgequery.EdgeQueryEventType;
import com.sconnect.server.common.data.edgequery.EdgeQueryObject;
import com.sconnect.server.common.data.edgequery.EdgeQuerySyncRequest;
import com.sconnect.server.common.data.edgequery.Entity;
import com.sconnect.server.common.data.edgequery.LatestTsKv;
import com.sconnect.server.common.data.edgequery.fields.EntityFields;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.common.data.relation.RelationTypeGroup;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.attributes.AttributesDao;
import com.sconnect.server.dao.dictionary.KeyDictionaryDao;
import com.sconnect.server.dao.entity.EntityDaoRegistry;
import com.sconnect.server.dao.group.EntityGroupDao;
import com.sconnect.server.dao.model.sql.AttributeKvEntity;
import com.sconnect.server.dao.model.sql.RelationEntity;
import com.sconnect.server.dao.model.sqlts.dictionary.KeyDictionaryEntry;
import com.sconnect.server.dao.model.sqlts.latest.TsKvLatestEntity;
import com.sconnect.server.dao.sql.relation.RelationRepository;
import com.sconnect.server.dao.sqlts.latest.TsKvLatestRepository;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static com.sconnect.server.common.data.ObjectType.ATTRIBUTE_KV;
import static com.sconnect.server.common.data.ObjectType.ENTITY_GROUP;
import static com.sconnect.server.common.data.ObjectType.LATEST_TS_KV;
import static com.sconnect.server.common.data.ObjectType.RELATION;
import static com.sconnect.server.common.data.ObjectType.edgeQueryTenantTypes;

@Slf4j
public abstract class EdgeQuerySyncService {

    @Value("${queue.edgeQuery.sync.entity_batch_size:10000}")
    private int entityBatchSize;
    @Value("${queue.edgeQuery.sync.ts_batch_size:10000}")
    private int tsBatchSize;
    @Autowired
    private EntityDaoRegistry entityDaoRegistry;
    @Autowired
    private AttributesDao attributesDao;
    @Autowired
    private KeyDictionaryDao keyDictionaryDao;
    @Autowired
    private RelationRepository relationRepository;
    @Autowired
    private EntityGroupDao entityGroupDao;
    @Autowired
    private TsKvLatestRepository tsKvLatestRepository;
    @Autowired
    @Lazy
    private DefaultEdgeQueryService edgeQueryService;

    private final ConcurrentHashMap<UUID, EntityIdInfo> entityInfoMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, String> keys = new ConcurrentHashMap<>();

    private final Map<ObjectType, AtomicInteger> counters = new ConcurrentHashMap<>();

    public abstract boolean isSyncNeeded();

    public void sync(EdgeQuerySyncRequest syncRequest) {
        log.info("Synchronizing data to EDGEQUERY");
        long startTs = System.currentTimeMillis();
        counters.clear();

        if (syncRequest.getObjectTypes() != null && !syncRequest.getObjectTypes().isEmpty()) {
            log.info("Sync request for entity types: {}", syncRequest.getObjectTypes());
            for (ObjectType objectType : syncRequest.getObjectTypes()) {
                syncObjectType(objectType);
            }
        } else {
            log.info("Sync request for all entity types");
            syncTenantEntities();
            syncEntityGroups();
            syncRelations();
            loadKeyDictionary();
            syncAttributes();
            syncLatestTimeseries();
        }

        counters.clear();
        log.info("Finished synchronizing data to EDGEQUERY in {} ms", (System.currentTimeMillis() - startTs));
    }

    private void syncObjectType(ObjectType objectType) {
        switch (objectType) {
            case ENTITY_GROUP -> syncEntityGroups();
            case RELATION -> syncRelations();
            case ATTRIBUTE_KV -> syncAttributes();
            case LATEST_TS_KV -> syncLatestTimeseries();
            default -> syncTenantEntity(objectType);
        }
    }

    private void process(TenantId tenantId, ObjectType type, EdgeQueryObject object) {
        AtomicInteger counter = counters.computeIfAbsent(type, t -> new AtomicInteger());
        if (counter.incrementAndGet() % 10000 == 0) {
            log.info("Processed {} {} objects", counter.get(), type);
        }
        edgeQueryService.processEvent(tenantId, type, EdgeQueryEventType.UPDATED, object);
    }

    private void syncTenantEntities() {
        for (ObjectType type : edgeQueryTenantTypes) {
            syncTenantEntity(type);
        }
    }

    private void syncTenantEntity(ObjectType type) {
        log.info("Synchronizing {} entities to EDGEQUERY", type);
        long ts = System.currentTimeMillis();
        EntityType entityType = type.toEntityType();
        Dao<?> dao = entityDaoRegistry.getDao(entityType);
        UUID lastId = UUID.fromString("00000000-0000-0000-0000-000000000000");
        while (true) {
            var batch = dao.findNextBatch(lastId, entityBatchSize);
            if (batch.isEmpty()) {
                break;
            }
            for (EntityFields entityFields : batch) {
                TenantId tenantId = TenantId.fromUUID(entityFields.getTenantId());
                entityInfoMap.put(entityFields.getId(), new EntityIdInfo(entityType, tenantId));
                process(tenantId, type, new Entity(entityType, entityFields));
            }
            EntityFields lastRecord = batch.get(batch.size() - 1);
            lastId = lastRecord.getId();
        }
        log.info("Finished synchronizing {} entities to EDGEQUERY in {} ms", type, (System.currentTimeMillis() - ts));
    }
    private void syncEntityGroups() {
        log.info("Synchronizing entity groups to EDGEQUERY");
        long ts = System.currentTimeMillis();

        UUID lastId = UUID.fromString("00000000-0000-0000-0000-000000000000");
        while (true) {
            var batch = entityGroupDao.findNextBatch(lastId, entityBatchSize);
            if (batch.isEmpty()) {
                break;
            }
            for (EntityFields groupFields : batch) {
                EntityIdInfo entityIdInfo = entityInfoMap.get(groupFields.getOwnerId());
                if (entityIdInfo != null) {
                    entityInfoMap.put(groupFields.getId(), new EntityIdInfo(EntityType.ENTITY_GROUP, entityIdInfo.tenantId()));
                    process(entityIdInfo.tenantId(), ENTITY_GROUP, new Entity(EntityType.ENTITY_GROUP, groupFields));
                } else {
                    log.info("Entity group owner not found: {} ", groupFields);
                }
            }
            EntityFields lastRecord = batch.get(batch.size() - 1);
            lastId = lastRecord.getId();
        }
        log.info("Finished synchronizing entity groups to EDGEQUERY in {} ms", (System.currentTimeMillis() - ts));
    }

    private void syncRelations() {
        log.info("Synchronizing relations to EDGEQUERY");
        long ts = System.currentTimeMillis();
        UUID lastFromEntityId = UUID.fromString("00000000-0000-0000-0000-000000000000");
        String lastFromEntityType = "";
        String lastRelationTypeGroup = "";
        String lastRelationType = "";
        UUID lastToEntityId = UUID.fromString("00000000-0000-0000-0000-000000000000");
        String lastToEntityType = "";

        while (true) {
            List<RelationEntity> batch = relationRepository.findNextBatch(lastFromEntityId, lastFromEntityType, lastRelationTypeGroup,
                    lastRelationType, lastToEntityId, lastToEntityType, entityBatchSize);
            if (batch.isEmpty()) {
                break;
            }
            processRelationBatch(batch);

            RelationEntity lastRecord = batch.get(batch.size() - 1);
            lastFromEntityId = lastRecord.getFromId();
            lastFromEntityType = lastRecord.getFromType();
            lastRelationTypeGroup = lastRecord.getRelationTypeGroup();
            lastRelationType = lastRecord.getRelationType();
            lastToEntityId = lastRecord.getToId();
            lastToEntityType = lastRecord.getToType();
        }
        log.info("Finished synchronizing relations to EDGEQUERY in {} ms", (System.currentTimeMillis() - ts));
    }

    private void processRelationBatch(List<RelationEntity> relations) {
        for (RelationEntity relation : relations) {
            try {
                if (RelationTypeGroup.COMMON.name().equals(relation.getRelationTypeGroup()) || (RelationTypeGroup.FROM_ENTITY_GROUP.name().equals(relation.getRelationTypeGroup()))) {
                    EntityIdInfo entityIdInfo = entityInfoMap.get(relation.getFromId());
                    if (entityIdInfo != null) {
                        process(entityIdInfo.tenantId(), RELATION, relation.toData());
                    } else {
                        log.info("Relation from id not found: {} ", relation);
                    }
                }
            } catch (Exception e) {
                log.error("Failed to sync relation: {}", relation, e);
            }
        }
    }

    private void loadKeyDictionary() {
        log.info("Loading key dictionary");
        long ts = System.currentTimeMillis();
        var keyDictionaryEntries = new PageDataIterable<>(keyDictionaryDao::findAll, 10000);
        for (KeyDictionaryEntry keyDictionaryEntry : keyDictionaryEntries) {
            keys.put(keyDictionaryEntry.getKeyId(), keyDictionaryEntry.getKey());
        }
        log.info("Finished loading key dictionary in {} ms", (System.currentTimeMillis() - ts));
    }

    private void syncAttributes() {
        log.info("Synchronizing attributes to EDGEQUERY");
        long ts = System.currentTimeMillis();

        UUID lastEntityId = UUID.fromString("00000000-0000-0000-0000-000000000000");
        int lastAttributeType = Integer.MIN_VALUE;
        int lastAttributeKey = Integer.MIN_VALUE;

        while (true) {
            List<AttributeKvEntity> batch = attributesDao.findNextBatch(lastEntityId, lastAttributeType, lastAttributeKey, tsBatchSize);
            if (batch.isEmpty()) {
                break;
            }
            processAttributeBatch(batch);

            AttributeKvEntity lastRecord = batch.get(batch.size() - 1);
            lastEntityId = lastRecord.getId().getEntityId();
            lastAttributeType = lastRecord.getId().getAttributeType();
            lastAttributeKey = lastRecord.getId().getAttributeKey();
        }
        log.info("Finished synchronizing attributes to EDGEQUERY in {} ms", (System.currentTimeMillis() - ts));
    }

    private void processAttributeBatch(List<AttributeKvEntity> batch) {
        for (AttributeKvEntity attribute : batch) {
            try {
                attribute.setStrKey(getStrKeyOrFetchFromDb(attribute.getId().getAttributeKey()));
                UUID entityId = attribute.getId().getEntityId();
                EntityIdInfo entityIdInfo = entityInfoMap.get(entityId);
                if (entityIdInfo == null) {
                    log.debug("Skipping attribute with entity UUID {} as it is not found in entityInfoMap", entityId);
                    continue;
                }
                AttributeKv attributeKv = new AttributeKv(
                        EntityIdFactory.getByTypeAndUuid(entityIdInfo.entityType(), entityId),
                        AttributeScope.valueOf(attribute.getId().getAttributeType()),
                        attribute.toData(),
                        attribute.getVersion());
                process(entityIdInfo.tenantId(), ATTRIBUTE_KV, attributeKv);
            } catch (Exception e) {
                log.error("Failed to sync attribute: {}", attribute, e);
            }
        }
    }

    private void syncLatestTimeseries() {
        log.info("Synchronizing latest timeseries to EDGEQUERY");
        long ts = System.currentTimeMillis();
        UUID lastEntityId = UUID.fromString("00000000-0000-0000-0000-000000000000");
        int lastKey = Integer.MIN_VALUE;

        while (true) {
            List<TsKvLatestEntity> batch = tsKvLatestRepository.findNextBatch(lastEntityId, lastKey, tsBatchSize);
            if (batch.isEmpty()) {
                break;
            }
            processTsKvLatestBatch(batch);

            TsKvLatestEntity lastRecord = batch.get(batch.size() - 1);
            lastEntityId = lastRecord.getEntityId();
            lastKey = lastRecord.getKey();
        }
        log.info("Finished synchronizing latest timeseries to EDGEQUERY in {} ms", (System.currentTimeMillis() - ts));
    }

    private void processTsKvLatestBatch(List<TsKvLatestEntity> tsKvLatestEntities) {
        for (TsKvLatestEntity tsKvLatestEntity : tsKvLatestEntities) {
            try {
                String strKey = getStrKeyOrFetchFromDb(tsKvLatestEntity.getKey());
                if (strKey == null) {
                    log.debug("Skipping latest timeseries with key {} as it is not found in key dictionary", tsKvLatestEntity.getKey());
                    continue;
                }
                tsKvLatestEntity.setStrKey(strKey);
                UUID entityUuid = tsKvLatestEntity.getEntityId();
                EntityIdInfo entityIdInfo = entityInfoMap.get(entityUuid);
                if (entityIdInfo != null) {
                    EntityId entityId = EntityIdFactory.getByTypeAndUuid(entityIdInfo.entityType(), entityUuid);
                    LatestTsKv latestTsKv = new LatestTsKv(entityId, tsKvLatestEntity.toData(), tsKvLatestEntity.getVersion());
                    process(entityIdInfo.tenantId(), LATEST_TS_KV, latestTsKv);
                }
            } catch (Exception e) {
                log.error("Failed to sync latest timeseries: {}", tsKvLatestEntity, e);
            }
        }
    }

    private String getStrKeyOrFetchFromDb(int key) {
        String strKey = keys.get(key);
        if (strKey != null) {
            return strKey;
        } else {
            strKey = keyDictionaryDao.getKey(key);
            if (strKey != null) {
                keys.put(key, strKey);
            }
        }
        return strKey;
    }

    public record EntityIdInfo(EntityType entityType, TenantId tenantId) {}

}
