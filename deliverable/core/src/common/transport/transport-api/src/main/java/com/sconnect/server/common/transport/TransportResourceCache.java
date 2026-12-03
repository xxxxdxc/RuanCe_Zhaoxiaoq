// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport;

import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.id.TenantId;

import java.util.Optional;

public interface TransportResourceCache {

    Optional<ScResource> get(TenantId tenantId, ResourceType resourceType, String resourceId);

    void update(TenantId tenantId, ResourceType resourceType, String resourceI);

    void evict(TenantId tenantId, ResourceType resourceType, String resourceId);
}
