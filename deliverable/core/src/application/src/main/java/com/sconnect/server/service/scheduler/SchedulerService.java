// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.scheduler;

import com.sconnect.server.common.data.scheduler.SchedulerEventInfo;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.gen.transport.TransportProtos.SchedulerServiceMsgProto;

public interface SchedulerService {

    void onSchedulerEventAdded(SchedulerEventInfo event);

    void onSchedulerEventUpdated(SchedulerEventInfo event);

    void onSchedulerEventDeleted(SchedulerEventInfo event);

    void onQueueMsg(SchedulerServiceMsgProto msg, ScCallback callback);

}
