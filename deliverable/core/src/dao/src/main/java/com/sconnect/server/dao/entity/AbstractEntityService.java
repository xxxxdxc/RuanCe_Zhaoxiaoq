// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.entity;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Lazy;
import org.springframework.util.ConcurrentReferenceHashMap;
import com.sconnect.common.util.DebugModeUtil;
import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.HasDebugSettings;
import com.sconnect.server.common.data.HasName;
import com.sconnect.server.common.data.HasTenantId;
import com.sconnect.server.common.data.NameConflictStrategy;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.debug.DebugSettings;
import com.sconnect.server.common.data.id.HasId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.DaoUtil;
import com.sconnect.server.dao.alarm.AlarmService;
import com.sconnect.server.dao.cf.CalculatedFieldService;
import com.sconnect.server.dao.edge.EdgeService;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.housekeeper.CleanUpService;
import com.sconnect.server.dao.relation.RelationService;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.exception.DataValidationException;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static com.sconnect.server.common.data.UniquifyStrategy.RANDOM;

@Slf4j
public abstract class AbstractEntityService {

    private final ConcurrentMap<TenantId, ReentrantLock> entityCreationLocks = new ConcurrentReferenceHashMap<>(16);

    @Autowired
    protected ApplicationEventPublisher eventPublisher;

    @Lazy
    @Autowired
    protected RelationService relationService;

    @Lazy
    @Autowired
    protected AlarmService alarmService;

    @Lazy
    @Autowired
    protected EntityGroupService entityGroupService;

    @Lazy
    @Autowired
    protected CalculatedFieldService calculatedFieldService;

    @Lazy
    @Autowired(required = false)
    protected EdgeService edgeService;

    @Autowired
    @Lazy
    protected CleanUpService cleanUpService;

    @Autowired
    @Lazy
    protected ScTenantProfileCache scTenantProfileCache;

    @Autowired
    protected EntityDaoRegistry entityDaoRegistry;

    @Value("${debug.settings.default_duration:15}")
    private int defaultDebugDurationMinutes;

    protected <E extends HasId & HasTenantId> E saveEntity(E entity, Supplier<E> saveFunction) {
        if (entity.getId() == null) {
            ReentrantLock lock = entityCreationLocks.computeIfAbsent(entity.getTenantId(), id -> new ReentrantLock());
            lock.lock();
            try {
                return saveFunction.get();
            } finally {
                lock.unlock();
            }
        } else {
            return saveFunction.get();
        }
    }

    protected void createRelation(TenantId tenantId, EntityRelation relation) {
        log.debug("Creating relation: {}", relation);
        relationService.saveRelation(tenantId, relation);
    }

    protected void deleteRelation(TenantId tenantId, EntityRelation relation) {
        log.debug("Deleting relation: {}", relation);
        relationService.deleteRelation(tenantId, relation);
    }

    public static final void checkConstraintViolation(Exception t, String constraintName, String constraintMessage) {
        checkConstraintViolation(t, Collections.singletonMap(constraintName, constraintMessage));
    }

    public static final void checkConstraintViolation(Exception t, String constraintName1, String constraintMessage1, String constraintName2, String constraintMessage2) {
        checkConstraintViolation(t, Map.of(constraintName1, constraintMessage1, constraintName2, constraintMessage2));
    }

    public static final void checkConstraintViolation(Exception t, Map<String, String> constraints) {
        var exOpt = DaoUtil.extractConstraintViolationException(t);
        if (exOpt.isPresent()) {
            var ex = exOpt.get();
            if (StringUtils.isNotEmpty(ex.getConstraintName())) {
                var constraintName = ex.getConstraintName();
                for (var constraintMessage : constraints.entrySet()) {
                    if (DaoUtil.constraintNameMatches(constraintName, constraintMessage.getKey())) {
                        throw new DataValidationException(constraintMessage.getValue());
                    }
                }
            }
        }
    }

    protected void updateDebugSettings(TenantId tenantId, HasDebugSettings entity, long now) {
        if (entity.getDebugSettings() != null) {
            entity.setDebugSettings(entity.getDebugSettings().copy(getMaxDebugAllUntil(tenantId, now)));
        } else if (entity.isDebugMode()) {
            entity.setDebugSettings(DebugSettings.failuresOrUntil(getMaxDebugAllUntil(tenantId, now)));
            entity.setDebugMode(false);
        }
    }

    private long getMaxDebugAllUntil(TenantId tenantId, long now) {
        return now + TimeUnit.MINUTES.toMillis(DebugModeUtil.getMaxDebugAllDuration(scTenantProfileCache.get(tenantId).getDefaultProfileConfiguration().getMaxDebugModeDurationMinutes(), defaultDebugDurationMinutes));
    }

    protected <E extends HasId<?> & HasTenantId & HasName> void uniquifyEntityName(E entity, E oldEntity, Consumer<String> setName, EntityType entityType, NameConflictStrategy strategy) {
        Dao<?> dao = entityDaoRegistry.getDao(entityType);
        List<EntityInfo> existingEntities = dao.findEntityInfosByNamePrefix(entity.getTenantId(), entity.getName());
        Set<String> existingNames = existingEntities.stream()
                .filter(e -> (oldEntity == null || !e.getId().equals(oldEntity.getId())))
                .map(EntityInfo::getName)
                .collect(Collectors.toSet());

        if (existingNames.contains(entity.getName())) {
            String uniqueName = generateUniqueName(entity.getName(), existingNames, strategy);
            setName.accept(uniqueName);
        }
    }

    private String generateUniqueName(String baseName, Set<String> existingNames, NameConflictStrategy strategy) {
        String newName;
        int index = 1;
        String separator = strategy.separator();
        boolean isRandom = strategy.uniquifyStrategy() == RANDOM;

        do {
            String suffix = isRandom ? StringUtils.randomAlphanumeric(6) : String.valueOf(index++);
            newName = baseName + separator + suffix;
        } while (existingNames.contains(newName));

        return newName;
    }

}
