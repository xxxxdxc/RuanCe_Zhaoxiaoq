// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.scheduler;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.SchedulerEventId;
import com.sconnect.server.common.data.scheduler.SchedulerEvent;
import com.sconnect.server.common.data.scheduler.SchedulerEventInfo;

public interface ScSchedulerService {

    SchedulerEvent save(SchedulerEvent schedulerEvent, User user) throws SconnectException;

    void delete(SchedulerEvent schedulerEvent, User user) throws SconnectException;

    SchedulerEventInfo assignToEdge(SchedulerEventId schedulerEventId, Edge edge, User user) throws SconnectException;

    SchedulerEventInfo unassignFromEdge(SchedulerEventId schedulerEventId, Edge edge, User user) throws SconnectException;

}
