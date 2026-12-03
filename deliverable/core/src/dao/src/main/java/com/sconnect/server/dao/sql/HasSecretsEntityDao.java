// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.sql;

import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.TenantId;

import java.util.List;

public interface HasSecretsEntityDao {

    List<EntityInfo> findByTenantIdAndSecretPlaceholder(TenantId tenantId, String placeholder);

    EntityType getEntityType();

}
