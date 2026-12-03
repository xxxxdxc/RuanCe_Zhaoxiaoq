// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync.versioncontrol.repository;

import org.springframework.stereotype.Service;
import com.sconnect.server.cache.ScTransactionalCache;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.sync.versioncontrol.RepositoryAuthMethod;
import com.sconnect.server.common.data.sync.versioncontrol.RepositorySettings;
import com.sconnect.server.dao.settings.AdminSettingsService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.ScAbstractVersionControlSettingsService;

@Service
@ScCoreComponent
public class DefaultScRepositorySettingsService extends ScAbstractVersionControlSettingsService<RepositorySettings> implements ScRepositorySettingsService {

    public static final String SETTINGS_KEY = "entitiesVersionControl";

    public DefaultScRepositorySettingsService(AdminSettingsService adminSettingsService, ScTransactionalCache<TenantId, RepositorySettings> cache) {
        super(adminSettingsService, cache, RepositorySettings.class, SETTINGS_KEY);
    }

    @Override
    public RepositorySettings restore(TenantId tenantId, RepositorySettings settings) {
        RepositorySettings storedSettings = get(tenantId);
        if (storedSettings != null) {
            RepositoryAuthMethod authMethod = settings.getAuthMethod();
            if (RepositoryAuthMethod.USERNAME_PASSWORD.equals(authMethod) && settings.getPassword() == null) {
                settings.setPassword(storedSettings.getPassword());
            } else if (RepositoryAuthMethod.PRIVATE_KEY.equals(authMethod) && settings.getPrivateKey() == null) {
                settings.setPrivateKey(storedSettings.getPrivateKey());
                if (settings.getPrivateKeyPassword() == null) {
                    settings.setPrivateKeyPassword(storedSettings.getPrivateKeyPassword());
                }
            }
        }
        return settings;
    }

    @Override
    public RepositorySettings get(TenantId tenantId) {
        RepositorySettings settings = super.get(tenantId);
        if (settings != null) {
            settings = new RepositorySettings(settings);
        }
        return settings;
    }

}
