// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.sql.pat;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.pat.ApiKey;
import com.sconnect.server.dao.DaoUtil;
import com.sconnect.server.dao.model.sql.ApiKeyEntity;
import com.sconnect.server.dao.pat.ApiKeyDao;
import com.sconnect.server.dao.sql.JpaAbstractDao;
import com.sconnect.server.dao.util.SqlDao;

import org.springframework.data.domain.PageRequest;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@SqlDao
@Component
public class JpaApiKeyDao extends JpaAbstractDao<ApiKeyEntity, ApiKey> implements ApiKeyDao {

    @Autowired
    private ApiKeyRepository apiKeyRepository;

    @Override
    public ApiKey findByValue(String value) {
        return DaoUtil.getData(apiKeyRepository.findByValue(value));
    }

    @Override
    public ApiKey findInternalByDescription(TenantId tenantId, String description) {
        return DaoUtil.getData(apiKeyRepository.findFirstByTenantIdAndDescriptionAndInternal(tenantId.getId(), description, true));
    }

    @Override
    public Set<String> deleteByTenantId(TenantId tenantId) {
        return apiKeyRepository.deleteByTenantId(tenantId.getId());
    }

    @Override
    public Set<String> deleteByUserId(TenantId tenantId, UserId userId) {
        return apiKeyRepository.deleteByUserId(tenantId.getId(), userId.getId());
    }

    @Override
    public int deleteAllByExpirationTimeBefore(long ts) {
        return apiKeyRepository.deleteAllByExpirationTimeBefore(ts);
    }

    @Override
    public List<ApiKey> findByTenantIdAndUserId(TenantId tenantId, UserId userId) {
        return DaoUtil.convertDataList(apiKeyRepository.findByTenantIdAndUserId(tenantId.getId(), userId.getId()));
    }

    @Override
    public PageData<ApiKey> findByTenantId(TenantId tenantId, PageLink pageLink) {
        return DaoUtil.toPageData(apiKeyRepository.findByTenantId(tenantId.getId(), PageRequest.of(pageLink.getPage(), pageLink.getPageSize())));
    }

    @Override
    protected Class<ApiKeyEntity> getEntityClass() {
        return ApiKeyEntity.class;
    }

    @Override
    protected JpaRepository<ApiKeyEntity, UUID> getRepository() {
        return apiKeyRepository;
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.API_KEY;
    }

}
