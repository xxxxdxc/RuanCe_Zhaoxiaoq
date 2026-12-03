// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.resource;

import com.google.common.util.concurrent.FluentFuture;
import com.sconnect.server.common.data.ScResourceDataInfo;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;

public interface ScResourceDataCache {

    FluentFuture<ScResourceDataInfo> getResourceDataInfoAsync(TenantId tenantId, ScResourceId resourceId);

    void evictResourceData(TenantId tenantId, ScResourceId resourceId);
}
