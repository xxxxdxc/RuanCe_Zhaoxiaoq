// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.task;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.gen.transport.TransportProtos.TaskProto;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.memory.InMemoryStorage;
import com.sconnect.server.queue.memory.InMemoryScQueueProducer;

@Component
@ConditionalOnExpression("'${queue.type:null}' == 'in-memory'")
@RequiredArgsConstructor
public class InMemoryTaskProducerQueueFactory implements TaskProducerQueueFactory {

    private final InMemoryStorage storage;

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TaskProto>> createTaskProducer(JobType jobType) {
        return new InMemoryScQueueProducer<>(storage, jobType.getTasksTopic());
    }

}
