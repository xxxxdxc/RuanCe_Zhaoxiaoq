// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync.versioncontrol.autocommit;

import org.springframework.stereotype.Service;
import com.sconnect.server.cache.ScTransactionalCache;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.sync.versioncontrol.AutoCommitSettings;
import com.sconnect.server.dao.settings.AdminSettingsService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.ScAbstractVersionControlSettingsService;

@Service
@ScCoreComponent
public class DefaultScAutoCommitSettingsService extends ScAbstractVersionControlSettingsService<AutoCommitSettings> implements ScAutoCommitSettingsService {

    public static final String SETTINGS_KEY = "autoCommitSettings";

    public DefaultScAutoCommitSettingsService(AdminSettingsService adminSettingsService, ScTransactionalCache<TenantId, AutoCommitSettings> cache) {
        super(adminSettingsService, cache, AutoCommitSettings.class, SETTINGS_KEY);
    }

}
