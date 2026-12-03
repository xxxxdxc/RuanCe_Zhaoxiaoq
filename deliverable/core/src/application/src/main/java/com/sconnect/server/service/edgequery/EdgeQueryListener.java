// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edgequery;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.msg.edgequery.EdgeQueryService;
import com.sconnect.server.dao.eventsourcing.DeleteEntityEvent;
import com.sconnect.server.dao.eventsourcing.RelationActionEvent;
import com.sconnect.server.dao.eventsourcing.SaveEntityEvent;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(value = "queue.edgeQuery.sync.enabled", havingValue = "true")
public class EdgeQueryListener {

    private final EdgeQueryService edgeQueryService;

    @TransactionalEventListener(fallbackExecution = true)
    public void onUpdate(SaveEntityEvent<?> event) {
        if (event.getEntityId() == null || event.getEntity() == null) {
            return;
        }
        edgeQueryService.onUpdate(event.getTenantId(), event.getEntityId(), event.getEntity());
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onDelete(DeleteEntityEvent<?> event) {
        if (event.getEntityId() == null) {
            return;
        }
        edgeQueryService.onDelete(event.getTenantId(), event.getEntityId(), event.getEntity());
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void handleEvent(RelationActionEvent relationEvent) {
        if (relationEvent.getActionType() == ActionType.RELATION_ADD_OR_UPDATE) {
            edgeQueryService.onUpdate(relationEvent.getTenantId(), ObjectType.RELATION, relationEvent.getRelation());
        } else if (relationEvent.getActionType() == ActionType.RELATION_DELETED) {
            edgeQueryService.onDelete(relationEvent.getTenantId(), ObjectType.RELATION, relationEvent.getRelation());
        }
    }

}
