// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.scheduler;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.SchedulerEventId;
import com.sconnect.server.common.data.scheduler.SchedulerEvent;
import com.sconnect.server.common.data.scheduler.SchedulerEventInfo;
import com.sconnect.server.dao.scheduler.SchedulerEventService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;

@Service
@ScCoreComponent
@RequiredArgsConstructor
public class DefaultScSchedulerService extends AbstractScEntityService implements ScSchedulerService {

    private final SchedulerEventService schedulerEventService;

    @Override
    public SchedulerEvent save(SchedulerEvent schedulerEvent, User user) throws SconnectException {
        try {
            SchedulerEvent savedSchedulerEvent = checkNotNull(schedulerEventService.saveSchedulerEvent(schedulerEvent));
            logEntityActionService.logEntityAction(user.getTenantId(), savedSchedulerEvent.getId(), savedSchedulerEvent,
                    savedSchedulerEvent.getCustomerId(),
                    schedulerEvent.getId() == null ? ActionType.ADDED : ActionType.UPDATED, user);
            return savedSchedulerEvent;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(user.getTenantId(), emptyId(EntityType.SCHEDULER_EVENT), schedulerEvent,
                    schedulerEvent.getId() == null ? ActionType.ADDED : ActionType.UPDATED, user, e);
            throw e;
        }
    }

    @Override
    public void delete(SchedulerEvent schedulerEvent, User user) throws SconnectException {
        ActionType actionType = ActionType.DELETED;
        SchedulerEventId schedulerEventId = schedulerEvent.getId();
        try {
            schedulerEventService.deleteSchedulerEvent(user.getTenantId(), schedulerEventId);
            logEntityActionService.logEntityAction(user.getTenantId(), schedulerEventId, schedulerEvent,
                    schedulerEvent.getCustomerId(), actionType, user, schedulerEventId.getId());
        } catch (Exception e) {
            logEntityActionService.logEntityAction(user.getTenantId(), emptyId(EntityType.SCHEDULER_EVENT),
                    actionType, user, e, schedulerEventId.getId());
            throw e;
        }
    }

    @Override
    public SchedulerEventInfo assignToEdge(SchedulerEventId schedulerEventId, Edge edge, User user) throws SconnectException {
        try {
            SchedulerEventInfo savedSchedulerEvent = checkNotNull(schedulerEventService.assignSchedulerEventToEdge(user.getTenantId(), schedulerEventId, edge.getId()));
            logEntityActionService.logEntityAction(user.getTenantId(), schedulerEventId, savedSchedulerEvent,
                    ActionType.ASSIGNED_TO_EDGE, user, schedulerEventId.getId(), savedSchedulerEvent.getName(), edge.getId().getId(), edge.getName());
            return savedSchedulerEvent;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(user.getTenantId(), emptyId(EntityType.SCHEDULER_EVENT),
                    ActionType.ASSIGNED_TO_EDGE, user, e, schedulerEventId.getId(), edge.getId().getId());

            throw e;
        }
    }

    @Override
    public SchedulerEventInfo unassignFromEdge(SchedulerEventId schedulerEventId, Edge edge, User user) throws SconnectException {
        try {
            SchedulerEventInfo savedSchedulerEvent = checkNotNull(schedulerEventService.unassignSchedulerEventFromEdge(user.getTenantId(), schedulerEventId, edge.getId()));
            logEntityActionService.logEntityAction(user.getTenantId(), schedulerEventId, savedSchedulerEvent, ActionType.UNASSIGNED_FROM_EDGE,
                    user, schedulerEventId.getId(), savedSchedulerEvent.getName(), edge.getId().getId(), edge.getName());
            return savedSchedulerEvent;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(user.getTenantId(), emptyId(EntityType.SCHEDULER_EVENT),
                    ActionType.UNASSIGNED_FROM_EDGE, user, e, schedulerEventId.getId());
            throw e;
        }
    }

}
