// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.translation;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.translation.CustomTranslation;
import com.sconnect.server.dao.model.sql.CustomTranslationCompositeKey;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("CustomTranslationCache")
public class CustomTranslationCaffeineCache extends CaffeineScTransactionalCache<CustomTranslationCompositeKey, CustomTranslation> {

    public CustomTranslationCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.CUSTOM_TRANSLATION_CACHE);
    }

}
