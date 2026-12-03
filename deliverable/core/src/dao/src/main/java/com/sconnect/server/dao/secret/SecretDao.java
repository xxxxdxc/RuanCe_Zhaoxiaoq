// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.secret;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.secret.Secret;
import com.sconnect.server.dao.Dao;

import java.util.Map;

public interface SecretDao extends Dao<Secret> {

    PageData<Secret> findByTenantId(TenantId tenantId, PageLink pageLink);

    Secret findByName(TenantId tenantId, String key);

    void deleteByTenantId(TenantId tenantId);

    Map<String, Long> countSecretsPerType();

}
