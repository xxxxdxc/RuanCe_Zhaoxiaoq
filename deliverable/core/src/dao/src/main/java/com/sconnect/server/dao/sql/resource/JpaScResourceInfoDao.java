// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.sql.resource;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.ResourceSubType;
import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.ScResourceInfoFilter;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.util.CollectionsUtil;
import com.sconnect.server.dao.DaoUtil;
import com.sconnect.server.dao.model.sql.ScResourceInfoEntity;
import com.sconnect.server.dao.resource.ScResourceInfoDao;
import com.sconnect.server.dao.sql.JpaAbstractDao;
import com.sconnect.server.dao.util.SqlDao;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.sconnect.server.dao.DaoUtil.toUUIDs;

@Slf4j
@Component
@SqlDao
public class JpaScResourceInfoDao extends JpaAbstractDao<ScResourceInfoEntity, ScResourceInfo> implements ScResourceInfoDao {

    @Autowired
    private ScResourceInfoRepository resourceInfoRepository;

    @Override
    protected Class<ScResourceInfoEntity> getEntityClass() {
        return ScResourceInfoEntity.class;
    }

    @Override
    protected JpaRepository<ScResourceInfoEntity, UUID> getRepository() {
        return resourceInfoRepository;
    }

    @Override
    public PageData<ScResourceInfo> findAllTenantResourcesByTenantId(ScResourceInfoFilter filter, PageLink pageLink) {
        Set<ResourceType> resourceTypes = filter.getResourceTypes();
        if (CollectionsUtil.isEmpty(resourceTypes)) {
            resourceTypes = EnumSet.allOf(ResourceType.class);
        }
        Set<ResourceSubType> resourceSubTypes = filter.getResourceSubTypes();
        return DaoUtil.toPageData(resourceInfoRepository
                .findAllTenantResourcesByTenantId(
                        filter.getTenantId().getId(), TenantId.NULL_UUID,
                        resourceTypes.stream().map(Enum::name).collect(Collectors.toList()),
                        CollectionsUtil.isEmpty(resourceSubTypes) ? null :
                                resourceSubTypes.stream().map(Enum::name).collect(Collectors.toList()),
                        Objects.toString(pageLink.getTextSearch(), ""),
                        DaoUtil.toPageable(pageLink)));
    }

    @Override
    public PageData<ScResourceInfo> findTenantResourcesByTenantId(ScResourceInfoFilter filter, PageLink pageLink) {
        Set<ResourceType> resourceTypes = filter.getResourceTypes();
        if (CollectionsUtil.isEmpty(resourceTypes)) {
            resourceTypes = EnumSet.allOf(ResourceType.class);
        }
        var resourceTypesList = resourceTypes.stream().map(Enum::name).collect(Collectors.toList());
        Set<ResourceSubType> resourceSubTypes = filter.getResourceSubTypes();
        var resourceSubTypesList = CollectionsUtil.isEmpty(resourceSubTypes) ? null :
                resourceSubTypes.stream().map(Enum::name).collect(Collectors.toList());
        if (filter.getCustomerId() != null) {
            return DaoUtil.toPageData(resourceInfoRepository
                    .findTenantResourcesByCustomerId(
                            filter.getTenantId().getId(),
                            filter.getCustomerId().getId(),
                            resourceTypesList,
                            resourceSubTypesList,
                            pageLink.getTextSearch(),
                            DaoUtil.toPageable(pageLink)));
        } else {
            return DaoUtil.toPageData(resourceInfoRepository
                    .findTenantResourcesByTenantId(
                            filter.getTenantId().getId(),
                            resourceTypesList,
                            resourceSubTypesList,
                            pageLink.getTextSearch(),
                            DaoUtil.toPageable(pageLink)));
        }
    }

    @Override
    public ScResourceInfo findByTenantIdAndKey(TenantId tenantId, ResourceType resourceType, String resourceKey) {
        return DaoUtil.getData(resourceInfoRepository.findByTenantIdAndResourceTypeAndResourceKey(tenantId.getId(), resourceType.name(), resourceKey));
    }

    @Override
    public ScResourceInfo findByTenantIdAndCustomerIdAndKey(TenantId tenantId, CustomerId customerId, ResourceType resourceType, String resourceKey) {
        return DaoUtil.getData(resourceInfoRepository.findByTenantIdAndCustomerIdAndResourceTypeAndResourceKey(tenantId.getId(), customerId.getId(), resourceType.name(), resourceKey));
    }

    @Override
    public boolean existsByTenantIdAndResourceTypeAndResourceKey(TenantId tenantId, ResourceType resourceType, String resourceKey) {
        return resourceInfoRepository.existsByTenantIdAndResourceTypeAndResourceKey(tenantId.getId(), resourceType.name(), resourceKey);
    }

    @Override
    public Set<String> findKeysByTenantIdAndResourceTypeAndResourceKeyPrefix(TenantId tenantId, ResourceType resourceType, String prefix) {
        return resourceInfoRepository.findKeysByTenantIdAndResourceTypeAndResourceKeyStartingWith(tenantId.getId(), resourceType.name(), prefix);
    }

    @Override
    public List<ScResourceInfo> findByTenantIdAndEtagAndKeyStartingWith(TenantId tenantId, String etag, String query) {
        return DaoUtil.convertDataList(resourceInfoRepository.findByTenantIdAndEtagAndResourceKeyStartingWith(tenantId.getId(), etag, query));
    }

    @Override
    public ScResourceInfo findSystemOrTenantResourceByEtag(TenantId tenantId, ResourceType resourceType, String etag) {
        return DaoUtil.getData(resourceInfoRepository.findSystemOrTenantResourceByEtag(tenantId.getId(), resourceType.name(), etag));
    }

    @Override
    public ScResourceInfo findSystemOrCustomerImageByEtag(TenantId tenantId, CustomerId customerId, ResourceType resourceType, String etag) {
        return DaoUtil.getData(resourceInfoRepository.findSystemOrCustomerImageByEtag(tenantId.getId(), customerId.getId(), resourceType.name(), etag));
    }

    @Override
    public boolean existsByPublicResourceKey(ResourceType resourceType, String publicResourceKey) {
        return resourceInfoRepository.existsByResourceTypeAndPublicResourceKey(resourceType.name(), publicResourceKey);
    }

    @Override
    public ScResourceInfo findPublicResourceByKey(ResourceType resourceType, String publicResourceKey) {
        return DaoUtil.getData(resourceInfoRepository.findByResourceTypeAndPublicResourceKeyAndIsPublicTrue(resourceType.name(), publicResourceKey));
    }

    @Override
    public List<ScResourceInfo> findSystemOrTenantResourcesByIds(TenantId tenantId, List<ScResourceId> resourceIds) {
        return DaoUtil.convertDataList(resourceInfoRepository.findSystemOrTenantResourcesByIdIn(tenantId.getId(), TenantId.NULL_UUID, toUUIDs(resourceIds)));
    }
}
