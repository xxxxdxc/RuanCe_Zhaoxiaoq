// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.task;

import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.gen.transport.TransportProtos.JobStatsMsg;
import com.sconnect.server.gen.transport.TransportProtos.TaskProto;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

public interface TaskProcessorQueueFactory {

    ScQueueConsumer<ScProtoQueueMsg<TaskProto>> createTaskConsumer(JobType jobType);

    ScQueueProducer<ScProtoQueueMsg<JobStatsMsg>> createJobStatsProducer();

}
