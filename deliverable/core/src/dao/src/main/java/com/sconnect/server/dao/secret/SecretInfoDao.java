// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.secret;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.secret.SecretInfo;
import com.sconnect.server.dao.Dao;

import java.util.List;

public interface SecretInfoDao extends Dao<SecretInfo> {

    PageData<SecretInfo> findByTenantId(TenantId tenantId, PageLink pageLink);

    SecretInfo findByName(TenantId tenantId, String name);

    List<String> findAllNamesByTenantId(TenantId tenantId);

}
