// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.job;

import jakarta.annotation.PreDestroy;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.common.data.id.JobId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.JobStats;
import com.sconnect.server.common.data.job.task.TaskResult;
import com.sconnect.server.dao.job.JobService;
import com.sconnect.server.gen.transport.TransportProtos.JobStatsMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.QueueConsumerManager;
import com.sconnect.server.queue.provider.ScCoreQueueFactory;
import com.sconnect.server.queue.settings.TasksQueueConfig;
import com.sconnect.server.queue.util.AfterStartUp;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@ScCoreComponent
@Component
@Slf4j
public class JobStatsProcessor {

    private final JobService jobService;
    private final TasksQueueConfig queueConfig;
    private final QueueConsumerManager<ScProtoQueueMsg<JobStatsMsg>> jobStatsConsumer;
    private final ExecutorService consumerExecutor;

    public JobStatsProcessor(JobService jobService,
                             TasksQueueConfig queueConfig,
                             ScCoreQueueFactory queueFactory) {
        this.jobService = jobService;
        this.queueConfig = queueConfig;
        this.consumerExecutor = Executors.newCachedThreadPool(SconnectThreadFactory.forName("job-stats-consumer"));
        this.jobStatsConsumer = QueueConsumerManager.<ScProtoQueueMsg<JobStatsMsg>>builder()
                .name("job-stats")
                .msgPackProcessor(this::processStats)
                .pollInterval(queueConfig.getStatsPollInterval())
                .consumerCreator(queueFactory::createJobStatsConsumer)
                .consumerExecutor(consumerExecutor)
                .build();
    }

    @AfterStartUp(order = AfterStartUp.REGULAR_SERVICE)
    public void afterStartUp() {
        jobStatsConsumer.subscribe();
        jobStatsConsumer.launch();
    }

    @SneakyThrows
    private void processStats(List<ScProtoQueueMsg<JobStatsMsg>> msgs, ScQueueConsumer<ScProtoQueueMsg<JobStatsMsg>> consumer) {
        Map<JobId, JobStats> stats = new HashMap<>();

        for (ScProtoQueueMsg<JobStatsMsg> msg : msgs) {
            JobStatsMsg statsMsg = msg.getValue();
            TenantId tenantId = TenantId.fromUUID(new UUID(statsMsg.getTenantIdMSB(), statsMsg.getTenantIdLSB()));
            JobId jobId = new JobId(new UUID(statsMsg.getJobIdMSB(), statsMsg.getJobIdLSB()));
            JobStats jobStats = stats.computeIfAbsent(jobId, __ -> new JobStats(tenantId, jobId));

            if (statsMsg.hasTaskResult()) {
                TaskResult taskResult = JacksonUtil.fromString(statsMsg.getTaskResult().getValue(), TaskResult.class);
                jobStats.getTaskResults().add(taskResult);
            }
            if (statsMsg.hasTotalTasksCount()) {
                jobStats.setTotalTasksCount(statsMsg.getTotalTasksCount());
            }
        }

        stats.forEach((jobId, jobStats) -> {
            TenantId tenantId = jobStats.getTenantId();
            try {
                log.debug("[{}][{}] Processing job stats: {}", tenantId, jobId, stats);
                jobService.processStats(tenantId, jobId, jobStats);
            } catch (Exception e) {
                log.error("[{}][{}] Failed to process job stats: {}", tenantId, jobId, jobStats, e);
            }
        });
        consumer.commit();

        Thread.sleep(queueConfig.getStatsProcessingInterval());
    }

    @PreDestroy
    private void destroy() {
        jobStatsConsumer.stop();
        consumerExecutor.shutdownNow();
    }

}
