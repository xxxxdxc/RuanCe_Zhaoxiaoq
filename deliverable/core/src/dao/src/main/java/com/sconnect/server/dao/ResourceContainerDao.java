// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao;

import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.id.HasId;
import com.sconnect.server.common.data.id.TenantId;

import java.util.List;

public interface ResourceContainerDao<T extends HasId<?>> {

    List<EntityInfo> findByTenantIdAndResource(TenantId tenantId, String reference, int limit);

    List<EntityInfo> findByResource(String reference, int limit);

}
