// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.pat;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.pat.ApiKey;
import com.sconnect.server.dao.Dao;

import java.util.List;
import java.util.Set;

public interface ApiKeyDao extends Dao<ApiKey> {

    ApiKey findByValue(String value);

    ApiKey findInternalByDescription(TenantId tenantId, String description);

    Set<String> deleteByTenantId(TenantId tenantId);

    Set<String> deleteByUserId(TenantId tenantId, UserId userId);

    int deleteAllByExpirationTimeBefore(long ts);

    List<ApiKey> findByTenantIdAndUserId(TenantId tenantId, UserId userId);

    PageData<ApiKey> findByTenantId(TenantId tenantId, PageLink pageLink);

}
