// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.cache.edge;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;

@Data
@RequiredArgsConstructor
public class RelatedEdgesEvictEvent {

    private final TenantId tenantId;
    private final EntityId entityId;

}
