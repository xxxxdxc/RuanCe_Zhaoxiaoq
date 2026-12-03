// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.eventsourcing;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;

@Builder
@Data
public class SaveEntityEvent<T> {
    private final TenantId tenantId;
    private final T entity;
    private final T oldEntity;
    private final EntityId entityId;
    private final Boolean created;
    private final Boolean broadcastEvent;
}
