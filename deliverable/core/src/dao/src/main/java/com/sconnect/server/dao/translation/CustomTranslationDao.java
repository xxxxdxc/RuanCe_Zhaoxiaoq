// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.translation;

import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.translation.CustomTranslation;
import com.sconnect.server.dao.model.sql.CustomTranslationCompositeKey;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface CustomTranslationDao {

    CustomTranslation save(TenantId tenantId, CustomTranslation customTranslation);

    CustomTranslation findById(TenantId tenantId, CustomTranslationCompositeKey key);

    void removeById(TenantId tenantId, CustomTranslationCompositeKey key);

    Set<String> findLocalesByTenantIdAndCustomerId(TenantId tenantId, CustomerId customerId);

    List<CustomTranslationCompositeKey> findCustomTranslationByTenantId(UUID tenantId);
}
