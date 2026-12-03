// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.secret;

import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ScSecretDeleteResult;
import com.sconnect.server.common.data.id.SecretId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.secret.Secret;
import com.sconnect.server.common.data.secret.SecretInfo;
import com.sconnect.server.dao.entity.EntityDaoService;

import java.util.List;
import java.util.Map;

public interface SecretService extends EntityDaoService {

    Secret saveSecret(TenantId tenantId, Secret secret);

    ScSecretDeleteResult deleteSecret(TenantId tenantId, SecretInfo secretInfo);

    SecretInfo findSecretInfoById(TenantId tenantId, SecretId secretId);

    Secret findSecretById(TenantId tenantId, SecretId secretId);

    Secret findSecretByName(TenantId tenantId, String name);

    SecretInfo findSecretInfoByName(TenantId tenantId, String name);

    List<String> findSecretNamesByTenantId(TenantId tenantId);

    PageData<Secret> findSecretsByTenantId(TenantId tenantId, PageLink pageLink);

    PageData<SecretInfo> findSecretInfosByTenantId(TenantId tenantId, PageLink pageLink);

    Map<EntityType, List<EntityInfo>> findEntitiesBySecret(TenantId tenantId, SecretInfo secretInfo);

}
