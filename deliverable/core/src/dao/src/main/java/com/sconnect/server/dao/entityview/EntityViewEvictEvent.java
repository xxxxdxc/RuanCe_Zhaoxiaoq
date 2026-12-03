// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.entityview;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.EntityView;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityViewId;
import com.sconnect.server.common.data.id.TenantId;

@Data
@RequiredArgsConstructor
@AllArgsConstructor
class EntityViewEvictEvent {

    private final TenantId tenantId;
    private final EntityViewId entityViewId;
    private final EntityId newEntityId;
    private final EntityId oldEntityId;
    private final String newName;
    private final String oldName;
    private EntityView savedEntityView;

}
