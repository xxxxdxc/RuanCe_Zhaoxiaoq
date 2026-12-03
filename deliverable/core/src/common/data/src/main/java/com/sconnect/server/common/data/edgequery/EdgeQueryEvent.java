// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.edgequery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.id.TenantId;

@Data
@AllArgsConstructor
@Builder
public class EdgeQueryEvent {
    
    private final TenantId tenantId;
    private final ObjectType objectType;
    private final EdgeQueryEventType eventType;
    private final EdgeQueryObject object;

}
