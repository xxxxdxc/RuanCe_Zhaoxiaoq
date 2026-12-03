// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.sql.resource;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ResourceSubType;
import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.ScResourceDataInfo;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.DaoUtil;
import com.sconnect.server.dao.TenantEntityDao;
import com.sconnect.server.dao.model.sql.ScResourceEntity;
import com.sconnect.server.dao.resource.ScResourceDao;
import com.sconnect.server.dao.sql.JpaAbstractDao;
import com.sconnect.server.dao.util.SqlDao;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@SqlDao
public class JpaScResourceDao extends JpaAbstractDao<ScResourceEntity, ScResource> implements ScResourceDao, TenantEntityDao<ScResource> {

    private final ScResourceRepository resourceRepository;

    public JpaScResourceDao(ScResourceRepository resourceRepository) {
        this.resourceRepository = resourceRepository;
    }

    @Override
    protected Class<ScResourceEntity> getEntityClass() {
        return ScResourceEntity.class;
    }

    @Override
    protected JpaRepository<ScResourceEntity, UUID> getRepository() {
        return resourceRepository;
    }

    @Override
    public ScResource findResourceByTenantIdAndKey(TenantId tenantId, ResourceType resourceType, String resourceKey) {
        return DaoUtil.getData(resourceRepository.findByTenantIdAndResourceTypeAndResourceKey(tenantId.getId(), resourceType.name(), resourceKey));
    }

    @Override
    public PageData<ScResource> findAllByTenantId(TenantId tenantId, PageLink pageLink) {
        return DaoUtil.toPageData(resourceRepository.findAllByTenantId(tenantId.getId(), DaoUtil.toPageable(pageLink)));
    }

    @Override
    public PageData<ScResource> findResourcesByTenantIdAndResourceType(TenantId tenantId,
                                                                       ResourceType resourceType,
                                                                       ResourceSubType resourceSubType,
                                                                       PageLink pageLink) {
        return DaoUtil.toPageData(resourceRepository.findResourcesPage(
                tenantId.getId(),
                TenantId.SYS_TENANT_ID.getId(),
                resourceType.name(),
                resourceSubType != null ? resourceSubType.name() : null,
                pageLink.getTextSearch(),
                DaoUtil.toPageable(pageLink)
        ));
    }

    @Override
    public List<ScResource> findResourcesByTenantIdAndResourceType(TenantId tenantId, ResourceType resourceType,
                                                                   ResourceSubType resourceSubType,
                                                                   String[] objectIds,
                                                                   String searchText) {
        return objectIds == null ?
                DaoUtil.convertDataList(resourceRepository.findResources(
                        tenantId.getId(),
                        TenantId.SYS_TENANT_ID.getId(),
                        resourceType.name(),
                        resourceSubType != null ? resourceSubType.name() : null,
                        searchText)) :
                DaoUtil.convertDataList(resourceRepository.findResourcesByIds(
                        tenantId.getId(),
                        TenantId.SYS_TENANT_ID.getId(),
                        resourceType.name(), objectIds));
    }

    @Override
    public byte[] getResourceData(TenantId tenantId, ScResourceId resourceId) {
        return resourceRepository.getDataById(resourceId.getId());
    }

    @Override
    public byte[] getResourcePreview(TenantId tenantId, ScResourceId resourceId) {
        return resourceRepository.getPreviewById(resourceId.getId());
    }

    @Override
    public long getResourceSize(TenantId tenantId, ScResourceId resourceId) {
        return resourceRepository.getDataSizeById(resourceId.getId());
    }

    @Override
    public ScResourceDataInfo getResourceDataInfo(TenantId tenantId, ScResourceId resourceId) {
        return resourceRepository.getDataInfoById(resourceId.getId());
    }

    @Override
    public Long sumDataSizeByTenantId(TenantId tenantId) {
        return resourceRepository.sumDataSizeByTenantId(tenantId.getId());
    }

    @Override
    public ScResource findByTenantIdAndExternalId(UUID tenantId, UUID externalId) {
        return DaoUtil.getData(resourceRepository.findByTenantIdAndExternalId(tenantId, externalId));
    }

    @Override
    public PageData<ScResource> findByTenantId(UUID tenantId, PageLink pageLink) {
        return findAllByTenantId(TenantId.fromUUID(tenantId), pageLink);
    }

    @Override
    public PageData<ScResourceId> findIdsByTenantId(UUID tenantId, PageLink pageLink) {
        return DaoUtil.pageToPageData(resourceRepository.findIdsByTenantId(tenantId, DaoUtil.toPageable(pageLink))
                .map(ScResourceId::new));
    }

    @Override
    public ScResourceId getExternalIdByInternal(ScResourceId internalId) {
        return DaoUtil.toEntityId(resourceRepository.getExternalIdByInternal(internalId.getId()), ScResourceId::new);
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.SC_RESOURCE;
    }

    @Override
    public void deleteAllTenantResourcesByResourceKey(String resourceKey) {
        this.resourceRepository.deleteAllTenantResourceByResourceKey(resourceKey);
    }
}
