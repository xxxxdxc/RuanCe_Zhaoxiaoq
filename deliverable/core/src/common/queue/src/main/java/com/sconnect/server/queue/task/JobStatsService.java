// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.task;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.id.JobId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.task.TaskResult;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.gen.transport.TransportProtos.JobStatsMsg;
import com.sconnect.server.gen.transport.TransportProtos.TaskResultProto;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

@Lazy
@Service
@Slf4j
public class JobStatsService {

    private final ScQueueProducer<ScProtoQueueMsg<JobStatsMsg>> producer;

    public JobStatsService(TaskProcessorQueueFactory queueFactory) {
        this.producer = queueFactory.createJobStatsProducer();
    }

    public void reportTaskResult(TenantId tenantId, JobId jobId, TaskResult result) {
        report(tenantId, jobId, JobStatsMsg.newBuilder()
                .setTaskResult(TaskResultProto.newBuilder()
                        .setValue(JacksonUtil.toString(result))
                        .build()));
    }

    public void reportAllTasksSubmitted(TenantId tenantId, JobId jobId, int tasksCount) {
        report(tenantId, jobId, JobStatsMsg.newBuilder()
                .setTotalTasksCount(tasksCount));
    }

    private void report(TenantId tenantId, JobId jobId, JobStatsMsg.Builder statsMsg) {
        log.debug("[{}][{}] Reporting: {}", tenantId, jobId, statsMsg);
        statsMsg.setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setJobIdMSB(jobId.getId().getMostSignificantBits())
                .setJobIdLSB(jobId.getId().getLeastSignificantBits());

        // using job id as msg key so that all stats for a certain job are submitted to the same partition
        ScProtoQueueMsg<JobStatsMsg> msg = new ScProtoQueueMsg<>(jobId.getId(), statsMsg.build());
        producer.send(TopicPartitionInfo.builder().topic(producer.getDefaultTopic()).build(), msg, ScQueueCallback.EMPTY);
    }

}
