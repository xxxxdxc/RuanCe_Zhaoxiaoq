// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.menu;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CaffeineScTransactionalCache;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.id.CustomMenuId;
import com.sconnect.server.common.data.menu.CustomMenu;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "caffeine", matchIfMissing = true)
@Service("CustomMenuCache")
public class CustomMenuCaffeineCache extends CaffeineScTransactionalCache<CustomMenuId, CustomMenu> {

    public CustomMenuCaffeineCache(CacheManager cacheManager) {
        super(cacheManager, CacheConstants.CUSTOM_MENU_CACHE);
    }

}
