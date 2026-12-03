// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.scheduler;

import com.google.common.util.concurrent.ListenableScheduledFuture;
import lombok.Data;
import com.sconnect.server.common.data.scheduler.SchedulerEventDescriptor;

@Data
class SchedulerEventMetaData {

    private final SchedulerEventDescriptor descriptor;
    private volatile ListenableScheduledFuture<?> nextTaskFuture;

}
