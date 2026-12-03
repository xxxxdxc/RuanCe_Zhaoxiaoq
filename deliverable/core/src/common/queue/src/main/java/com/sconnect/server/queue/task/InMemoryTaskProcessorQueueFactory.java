// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.task;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.gen.transport.TransportProtos.JobStatsMsg;
import com.sconnect.server.gen.transport.TransportProtos.TaskProto;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.memory.InMemoryStorage;
import com.sconnect.server.queue.memory.InMemoryScQueueConsumer;
import com.sconnect.server.queue.memory.InMemoryScQueueProducer;
import com.sconnect.server.queue.settings.TasksQueueConfig;

@Component
@ConditionalOnExpression("'${queue.type:null}'=='in-memory'")
@RequiredArgsConstructor
public class InMemoryTaskProcessorQueueFactory implements TaskProcessorQueueFactory {

    private final InMemoryStorage storage;
    private final TasksQueueConfig tasksQueueConfig;

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TaskProto>> createTaskConsumer(JobType jobType) {
        return new InMemoryScQueueConsumer<>(storage, jobType.getTasksTopic());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<JobStatsMsg>> createJobStatsProducer() {
        return new InMemoryScQueueProducer<>(storage, tasksQueueConfig.getStatsTopic());
    }

}
