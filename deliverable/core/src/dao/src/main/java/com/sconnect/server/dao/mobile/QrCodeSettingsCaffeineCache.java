// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.mobile;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.mobile.qrCodeSettings.QrCodeSettings;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("QrCodeSettingsCache")
public class QrCodeSettingsCaffeineCache extends CaffeineScTransactionalCache<TenantId, QrCodeSettings> {

    public QrCodeSettingsCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.QR_CODE_SETTINGS_CACHE);
    }

}
