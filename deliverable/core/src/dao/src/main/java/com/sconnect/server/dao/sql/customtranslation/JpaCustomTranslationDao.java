// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.sql.customtranslation;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.translation.CustomTranslation;
import com.sconnect.server.dao.DaoUtil;
import com.sconnect.server.dao.TenantEntityDao;
import com.sconnect.server.dao.model.sql.CustomTranslationCompositeKey;
import com.sconnect.server.dao.model.sql.CustomTranslationEntity;
import com.sconnect.server.dao.translation.CustomTranslationDao;
import com.sconnect.server.dao.util.SqlDao;

import java.util.List;
import java.util.Set;
import java.util.UUID;


@Component
@Slf4j
@SqlDao
public class JpaCustomTranslationDao implements CustomTranslationDao, TenantEntityDao<CustomTranslation> {

    @Autowired
    private CustomTranslationRepository customTranslationRepository;

    @Override
    public CustomTranslation save(TenantId tenantId, CustomTranslation customTranslation) {
        return DaoUtil.getData(customTranslationRepository.save(new CustomTranslationEntity(customTranslation)));
    }

    @Override
    public CustomTranslation findById(TenantId tenantId, CustomTranslationCompositeKey key) {
        return DaoUtil.getData(customTranslationRepository.findById(key));
    }

    @Override
    public void removeById(TenantId tenantId, CustomTranslationCompositeKey key) {
        customTranslationRepository.deleteById(key);
    }

    @Override
    public Set<String> findLocalesByTenantIdAndCustomerId(TenantId tenantId, CustomerId customerId) {
        return customTranslationRepository.findLocalesByTenantIdAndCustomerId(tenantId.getId(), customerId == null ? EntityId.NULL_UUID : customerId.getId());
    }

    @Override
    public List<CustomTranslationCompositeKey> findCustomTranslationByTenantId(UUID tenantId) {
        return customTranslationRepository.findByTenantId(tenantId);
    }

    @Override
    public PageData<CustomTranslation> findAllByTenantId(TenantId tenantId, PageLink pageLink) {
        return DaoUtil.toPageData(customTranslationRepository.findAllByTenantId(tenantId.getId(), DaoUtil.toPageable(pageLink, "tenantId", "customerId", "localeCode")));
    }

}
