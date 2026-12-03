// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.secret;

import com.google.common.util.concurrent.FluentFuture;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.secret.SecretCacheEvictEvent;
import com.sconnect.server.cache.secret.SecretCacheKey;
import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ScSecretDeleteResult;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.HasId;
import com.sconnect.server.common.data.id.SecretId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.secret.Secret;
import com.sconnect.server.common.data.secret.SecretInfo;
import com.sconnect.server.dao.encryptionkey.EncryptionService;
import com.sconnect.server.dao.entity.AbstractCachedEntityService;
import com.sconnect.server.dao.eventsourcing.DeleteEntityEvent;
import com.sconnect.server.dao.eventsourcing.SaveEntityEvent;
import com.sconnect.server.dao.service.validator.SecretDataValidator;
import com.sconnect.server.dao.sql.HasSecretsEntityDao;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.google.common.util.concurrent.MoreExecutors.directExecutor;
import static com.sconnect.server.dao.service.Validator.validateId;

@Slf4j
@Service
@RequiredArgsConstructor
public class SecretServiceImpl extends AbstractCachedEntityService<SecretCacheKey, Secret, SecretCacheEvictEvent> implements SecretService {

    private static final String INCORRECT_SECRET_ID = "Incorrect secretId ";

    private final SecretDao secretDao;
    private final SecretInfoDao secretInfoDao;
    private final SecretDataValidator secretValidator;
    private final EncryptionService encryptionService;

    private final Map<EntityType, HasSecretsEntityDao> hasSecretsEntityDaos = new EnumMap<>(EntityType.class);

    @Autowired
    private void setHasSecretsEntityDaos(List<HasSecretsEntityDao> hasSecretsEntityDaos) {
        hasSecretsEntityDaos.forEach(dao -> this.hasSecretsEntityDaos.put(dao.getEntityType(), dao));
    }

    @Override
    public void handleEvictEvent(SecretCacheEvictEvent event) {
        cache.evict(new SecretCacheKey(event.tenantId(), event.name()));
    }

    @Override
    public Secret saveSecret(TenantId tenantId, Secret secret) {
        log.trace("Executing saveSecret [{}]", secret);
        try {
            Secret old = secretValidator.validate(secret, Secret::getTenantId);

            boolean isValueUpdated = false;
            if (secret.getValue() != null) {
                byte[] encrypted = encryptionService.encrypt(tenantId, secret.getType(), secret.getValue().getBytes());
                secret.setEncryptedValue(encrypted);
                isValueUpdated = true;
            } else if (old != null) {
                secret.setEncryptedValue(old.getEncryptedValue());
            }

            Secret savedSecret = secretDao.save(tenantId, secret);
            publishEvictEvent(new SecretCacheEvictEvent(savedSecret.getTenantId(), savedSecret.getName()));
            eventPublisher.publishEvent(SaveEntityEvent.builder().tenantId(tenantId).entityId(savedSecret.getId()).entity(savedSecret).created(secret.getId() == null).broadcastEvent(isValueUpdated).build());
            return savedSecret;
        } catch (Exception e) {
            checkConstraintViolation(e, "secret_unq_key", "Secret with such name already exists!");
            throw e;
        }
    }

    @Override
    public ScSecretDeleteResult deleteSecret(TenantId tenantId, SecretInfo secretInfo) {
        SecretId secretId = secretInfo.getId();
        log.trace("Executing deleteSecret [{}]", secretId);
        validateId(secretId, id -> INCORRECT_SECRET_ID + id);
        return deleteSecret(tenantId, secretId, false);
    }

    @Override
    public void deleteEntity(TenantId tenantId, EntityId id, boolean force) {
        deleteSecret(tenantId, id, force);
    }

    private ScSecretDeleteResult deleteSecret(TenantId tenantId, EntityId entityId, boolean force) {
        UUID secretId = entityId.getId();
        validateId(secretId, id -> INCORRECT_SECRET_ID + id);
        ScSecretDeleteResult.ScSecretDeleteResultBuilder result = ScSecretDeleteResult.builder();
        boolean success = true;

        SecretInfo secretInfo = secretInfoDao.findById(tenantId, secretId);
        if (secretInfo == null) {
            if (!force) {
                success = false;
            }
            return result.success(success).build();
        }
        if (!force) {
            var entities = findEntitiesBySecret(tenantId, secretInfo);
            if (!entities.isEmpty()) {
                success = false;
                result.references(entities);
            }
        }
        if (success) {
            secretDao.removeById(tenantId, secretId);
            eventPublisher.publishEvent(DeleteEntityEvent.builder().tenantId(tenantId).entityId(secretInfo.getId()).build());
            publishEvictEvent(new SecretCacheEvictEvent(tenantId, secretInfo.getName()));
        }
        return result.success(success).build();
    }

    @Override
    public void deleteByTenantId(TenantId tenantId) {
        log.trace("Executing deleteSecretsByTenantId, tenantId [{}]", tenantId);
        secretDao.deleteByTenantId(tenantId);
    }

    @Override
    public Secret findSecretById(TenantId tenantId, SecretId secretId) {
        log.trace("Executing findSecretById [{}] [{}]", tenantId, secretId);
        return secretDao.findById(tenantId, secretId.getId());
    }

    @Override
    public SecretInfo findSecretInfoById(TenantId tenantId, SecretId secretId) {
        log.trace("Executing findSecretInfoById [{}] [{}]", tenantId, secretId);
        return secretInfoDao.findById(tenantId, secretId.getId());
    }

    @Override
    public Secret findSecretByName(TenantId tenantId, String name) {
        log.trace("Executing findSecretByName [{}] [{}]", tenantId, name);
        return cache.getAndPutInTransaction(new SecretCacheKey(tenantId, name),
                () -> secretDao.findByName(tenantId, name), true);
    }

    @Override
    public SecretInfo findSecretInfoByName(TenantId tenantId, String name) {
        log.trace("Executing findSecretInfoByName [{}] [{}]", tenantId, name);
        return secretInfoDao.findByName(tenantId, name);
    }

    @Override
    public List<String> findSecretNamesByTenantId(TenantId tenantId) {
        log.trace("Executing findSecretNamesByTenantId [{}]", tenantId);
        return secretInfoDao.findAllNamesByTenantId(tenantId);
    }

    @Override
    public PageData<Secret> findSecretsByTenantId(TenantId tenantId, PageLink pageLink) {
        log.trace("Executing findSecretsByTenantId [{}]", tenantId);
        return secretDao.findByTenantId(tenantId, pageLink);
    }

    @Override
    public PageData<SecretInfo> findSecretInfosByTenantId(TenantId tenantId, PageLink pageLink) {
        log.trace("Executing findSecretInfosByTenantId [{}]", tenantId);
        return secretInfoDao.findByTenantId(tenantId, pageLink);
    }

    @Override
    public Map<EntityType, List<EntityInfo>> findEntitiesBySecret(TenantId tenantId, SecretInfo secretInfo) {
        Map<EntityType, List<EntityInfo>> affectedEntities = new HashMap<>();
        String placeholder = String.format("${secret:%s;type:%s}", secretInfo.getName(), secretInfo.getType());
        hasSecretsEntityDaos.forEach((entityType, hasSecretsEntityDao) -> {
            var entities = hasSecretsEntityDao.findByTenantIdAndSecretPlaceholder(tenantId, placeholder);
            if (!entities.isEmpty()) {
                affectedEntities.put(entityType, entities);
            }
        });
        return affectedEntities;
    }

    @Override
    public Optional<HasId<?>> findEntity(TenantId tenantId, EntityId entityId) {
        return Optional.ofNullable(findSecretById(tenantId, new SecretId(entityId.getId())));
    }

    @Override
    public FluentFuture<Optional<HasId<?>>> findEntityAsync(TenantId tenantId, EntityId entityId) {
        return FluentFuture.from(secretDao.findByIdAsync(tenantId, entityId.getId()))
                .transform(Optional::ofNullable, directExecutor());
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.SECRET;
    }

}
