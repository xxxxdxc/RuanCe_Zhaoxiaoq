// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.task;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.SetCache;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.common.data.job.task.Task;
import com.sconnect.server.common.data.job.task.TaskResult;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.data.queue.QueueConfig;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.gen.transport.TransportProtos.TaskProto;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.MainQueueConsumerManager;
import com.sconnect.server.queue.discovery.QueueKey;
import com.sconnect.server.queue.discovery.event.PartitionChangeEvent;
import com.sconnect.server.queue.settings.TasksQueueConfig;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;

public abstract class TaskProcessor<T extends Task<R>, R extends TaskResult> {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    @Autowired
    private TaskProcessorQueueFactory queueFactory;
    @Autowired
    private JobStatsService statsService;
    @Autowired
    private TaskProcessorExecutors executors;
    @Autowired
    private TasksQueueConfig config;

    private QueueKey queueKey;
    private MainQueueConsumerManager<ScProtoQueueMsg<TaskProto>, QueueConfig> taskConsumer;
    private final ExecutorService taskExecutor = Executors.newCachedThreadPool(SconnectThreadFactory.forName(getJobType().name().toLowerCase() + "-task-processor"));

    protected final Map<Object, Pair<Task<R>, Future<R>>> currentTasks = new ConcurrentHashMap<>();

    private final SetCache<String> discarded = new SetCache<>(TimeUnit.MINUTES.toMillis(60));
    private final SetCache<String> failed = new SetCache<>(TimeUnit.MINUTES.toMillis(60));

    private final SetCache<UUID> deletedTenants = new SetCache<>(TimeUnit.MINUTES.toMillis(60));

    @PostConstruct
    public void init() {
        queueKey = new QueueKey(ServiceType.TASK_PROCESSOR, getJobType().name());
        taskConsumer = MainQueueConsumerManager.<ScProtoQueueMsg<TaskProto>, QueueConfig>builder()
                .queueKey(queueKey)
                .config(QueueConfig.of(true, config.getPollInterval()))
                .msgPackProcessor(this::processMsgs)
                .consumerCreator((queueConfig, tpi) -> queueFactory.createTaskConsumer(getJobType()))
                .consumerExecutor(executors.getConsumersExecutor())
                .scheduler(executors.getScheduler())
                .taskExecutor(executors.getMgmtExecutor())
                .build();
    }

    @EventListener
    public void onPartitionChangeEvent(PartitionChangeEvent event) {
        if (event.getServiceType() == ServiceType.TASK_PROCESSOR) {
            Set<TopicPartitionInfo> partitions = event.getNewPartitions().get(queueKey);
            taskConsumer.update(partitions);
        }
    }

    @EventListener
    public void onComponentLifecycle(ComponentLifecycleMsg event) {
        EntityId entityId = event.getEntityId();
        switch (entityId.getEntityType()) {
            case JOB -> {
                String tasksKey = event.getInfo().get("tasksKey").asText();
                if (event.getEvent() == ComponentLifecycleEvent.STOPPED) {
                    log.info("Adding job {} ({}) to discarded", entityId, tasksKey);
                    addToDiscarded(tasksKey);
                    cancelRunningTasks(tasksKey);
                } else if (event.getEvent() == ComponentLifecycleEvent.FAILED) {
                    log.info("Adding job {} ({}) to failed", entityId, tasksKey);
                    failed.add(tasksKey);
                    cancelRunningTasks(tasksKey);
                }
            }
            case TENANT -> {
                if (event.getEvent() == ComponentLifecycleEvent.DELETED) {
                    log.info("Adding tenant {} to deleted", entityId);
                    deletedTenants.add(entityId.getId());
                    cancelRunningTasks((TenantId) entityId);
                }
            }
        }
    }

    private void processMsgs(List<ScProtoQueueMsg<TaskProto>> msgs, ScQueueConsumer<ScProtoQueueMsg<TaskProto>> consumer, Object consumerKey, QueueConfig queueConfig) throws Exception {
        for (ScProtoQueueMsg<TaskProto> msg : msgs) {
            try {
                @SuppressWarnings("unchecked")
                T task = (T) JacksonUtil.fromString(msg.getValue().getValue(), Task.class);
                if (discarded.contains(task.getKey())) {
                    log.debug("Skipping task for discarded job {}: {}", task.getJobId(), task);
                    reportTaskDiscarded(task);
                    continue;
                } else if (failed.contains(task.getKey())) {
                    log.debug("Skipping task for failed job {}: {}", task.getJobId(), task);
                    continue;
                } else if (deletedTenants.contains(task.getTenantId().getId())) {
                    log.debug("Skipping task for deleted tenant {}: {}", task.getTenantId(), task);
                    continue;
                }

                processTask(task, consumerKey);
            } catch (InterruptedException e) {
                throw e;
            } catch (Exception e) {
                log.error("Failed to process msg: {}", msg, e);
            }
        }
        consumer.commit();
    }

    private void processTask(T task, Object consumerKey) throws InterruptedException {
        task.setAttempt(task.getAttempt() + 1);
        log.debug("Processing task: {}", task);
        Future<R> future = null;
        try {
            long startNs = System.nanoTime();
            long timeoutMs = getProcessingTimeout(task);

            future = taskExecutor.submit(() -> process(task));
            currentTasks.put(consumerKey, Pair.of(task, future));

            R result;
            try {
                result = future.get(timeoutMs, TimeUnit.MILLISECONDS);
            } catch (ExecutionException e) {
                throw e.getCause();
            } catch (TimeoutException e) {
                throw new TimeoutException("Timeout after " + timeoutMs + " ms");
            }

            long timingNs = System.nanoTime() - startNs;
            log.info("Processed task in {} ms: {}", timingNs / 1000000.0, task);
            reportTaskResult(task, result);
        } catch (InterruptedException e) {
            throw e;
        } catch (CancellationException e) {
            if (!failed.contains(task.getKey()) && !deletedTenants.contains(task.getTenantId().getId())) {
                reportTaskDiscarded(task);
            }
        } catch (Throwable e) {
            log.error("Failed to process task (attempt {}): {}", task.getAttempt(), task, e);
            if (task.getAttempt() <= task.getRetries()) {
                processTask(task, consumerKey);
            } else {
                reportTaskFailure(task, e);
            }
        } finally {
            if (future != null && !future.isDone()) {
                future.cancel(true);
            }
            currentTasks.remove(consumerKey);
        }
    }

    public abstract R process(T task) throws Exception;

    private void cancelRunningTasks(String tasksKey) {
        cancelRunningTasks(task -> task.getKey().equals(tasksKey));
    }

    private void cancelRunningTasks(TenantId tenantId) {
        cancelRunningTasks(task -> task.getTenantId().equals(tenantId));
    }

    private void cancelRunningTasks(Predicate<Task<R>> filter) {
        currentTasks.values().forEach(entry -> {
            Task<R> task = entry.getKey();
            Future<R> future = entry.getValue();
            if (filter.test(task)) {
                log.debug("Cancelling running task {}", task);
                future.cancel(true);
            }
        });
    }

    private void reportTaskFailure(T task, Throwable error) {
        R taskResult = task.toFailed(error);
        reportTaskResult(task, taskResult);
    }

    private void reportTaskDiscarded(T task) {
        R taskResult = task.toDiscarded();
        reportTaskResult(task, taskResult);
    }

    private void reportTaskResult(T task, R result) {
        result.setKey(task.getKey());
        result.setFinishTs(System.currentTimeMillis());
        statsService.reportTaskResult(task.getTenantId(), task.getJobId(), result);
    }

    public void addToDiscarded(String tasksKey) {
        discarded.add(tasksKey);
    }

    protected <V> V wait(Future<V> future) throws Exception {
        try {
            return future.get(); // will be interrupted after task processing timeout
        } catch (InterruptedException e) {
            future.cancel(true); // interrupting the underlying task
            throw e;
        }
    }

    @PreDestroy
    public void destroy() {
        taskConsumer.stop();
        taskConsumer.awaitStop();
        taskExecutor.shutdownNow();
    }

    public abstract long getProcessingTimeout(T task);

    public abstract JobType getJobType();

}
