// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.sql.secret;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.secret.Secret;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.dao.DaoUtil;
import com.sconnect.server.dao.model.sql.SecretEntity;
import com.sconnect.server.dao.secret.SecretDao;
import com.sconnect.server.dao.sql.JpaAbstractDao;
import com.sconnect.server.dao.util.SqlDao;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@SqlDao
@Component
public class JpaSecretDao extends JpaAbstractDao<SecretEntity, Secret> implements SecretDao {

    @Autowired
    private SecretRepository secretRepository;

    @Override
    public PageData<Secret> findByTenantId(TenantId tenantId, PageLink pageLink) {
        return DaoUtil.toPageData(secretRepository.findByTenantId(tenantId.getId(), pageLink.getTextSearch(), DaoUtil.toPageable(pageLink)));
    }

    @Override
    public Secret findByName(TenantId tenantId, String name) {
        return DaoUtil.getData(secretRepository.findByTenantIdAndName(tenantId.getId(), name));
    }

    @Override
    public void deleteByTenantId(TenantId tenantId) {
        secretRepository.deleteByTenantId(tenantId.getId());
    }

    @Override
    public Map<String, Long> countSecretsPerType() {
        return secretRepository.countSecretsPerType().stream().collect(Collectors.toMap(e -> e.getFirst().name(), ScPair::getSecond));
    }

    @Override
    protected Class<SecretEntity> getEntityClass() {
        return SecretEntity.class;
    }

    @Override
    protected JpaRepository<SecretEntity, UUID> getRepository() {
        return secretRepository;
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.SECRET;
    }

}
