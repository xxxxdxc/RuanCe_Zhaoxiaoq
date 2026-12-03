// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.translation;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.translation.CustomTranslation;
import com.sconnect.server.dao.translation.TranslationCacheKey;
import com.sconnect.server.service.custommenu.EtagCacheService;

public interface ScCustomTranslationService extends EtagCacheService<TranslationCacheKey> {

    void saveCustomTranslation(CustomTranslation customTranslation);

    void patchCustomTranslation(TenantId tenantId, CustomerId customerId, String localeCode, JsonNode customTranslation);

    void deleteCustomTranslationKey(TenantId tenantId, CustomerId customerId, String localeCode, String key);

    void deleteCustomTranslation(TenantId tenantId, CustomerId customerId, String localeCode);

}
