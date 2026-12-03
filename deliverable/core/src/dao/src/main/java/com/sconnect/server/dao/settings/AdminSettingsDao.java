// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.settings;

import com.sconnect.server.common.data.AdminSettings;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;

import java.util.UUID;

public interface AdminSettingsDao extends Dao<AdminSettings> {

    AdminSettings save(TenantId tenantId, AdminSettings adminSettings);

    AdminSettings findByTenantIdAndKey(UUID tenantId, String key);

    PageData<AdminSettings> findAllByTenantId(TenantId tenantId, PageLink pageLink);

    boolean removeByTenantIdAndKey(UUID tenantId, String key);

    void removeByTenantId(UUID tenantId);

}
