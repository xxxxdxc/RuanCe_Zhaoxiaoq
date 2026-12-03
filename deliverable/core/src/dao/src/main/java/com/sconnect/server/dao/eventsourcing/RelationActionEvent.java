// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.eventsourcing;

import lombok.Data;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.relation.EntityRelation;

@Data
public class RelationActionEvent {
    private final TenantId tenantId;
    private final EntityRelation relation;
    private final ActionType actionType;
}
