// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.common.consumer;

import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.common.data.queue.QueueConfig;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueMsg;
import com.sconnect.server.queue.common.consumer.ScQueueConsumerManagerTask.UpdateConfigTask;
import com.sconnect.server.queue.common.consumer.ScQueueConsumerManagerTask.UpdatePartitionsTask;
import com.sconnect.server.queue.common.consumer.ScQueueConsumerTask.ConsumerKey;
import com.sconnect.server.queue.kafka.ScKafkaConsumerTemplate;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
public class MainQueueConsumerManager<M extends ScQueueMsg, C extends QueueConfig> {

    @Getter
    protected final Object queueKey;
    @Getter
    protected C config;
    protected final MsgPackProcessor<M, C> msgPackProcessor;
    protected final BiFunction<C, TopicPartitionInfo, ScQueueConsumer<M>> consumerCreator;
    @Getter
    protected final ExecutorService consumerExecutor;
    @Getter
    protected final ScheduledExecutorService scheduler;
    @Getter
    protected final ExecutorService taskExecutor;
    protected final Consumer<Throwable> uncaughtErrorHandler;

    private final java.util.Queue<ScQueueConsumerManagerTask> tasks = new ConcurrentLinkedQueue<>();
    private final ReentrantLock lock = new ReentrantLock();

    @Getter
    private volatile Set<TopicPartitionInfo> partitions;
    protected volatile ConsumerWrapper<M> consumerWrapper;
    protected volatile boolean stopped;

    @Builder
    public MainQueueConsumerManager(Object queueKey, C config,
                                    MsgPackProcessor<M, C> msgPackProcessor,
                                    BiFunction<C, TopicPartitionInfo, ScQueueConsumer<M>> consumerCreator,
                                    ExecutorService consumerExecutor,
                                    ScheduledExecutorService scheduler,
                                    ExecutorService taskExecutor,
                                    Consumer<Throwable> uncaughtErrorHandler) {
        this.queueKey = queueKey;
        this.config = config;
        this.msgPackProcessor = msgPackProcessor;
        this.consumerCreator = consumerCreator;
        this.consumerExecutor = consumerExecutor;
        this.scheduler = scheduler;
        this.taskExecutor = taskExecutor;
        this.uncaughtErrorHandler = uncaughtErrorHandler;
        if (config != null) {
            init(config);
        }
    }

    public void init(C config) {
        this.config = config;
        this.consumerWrapper = createConsumerWrapper(config);
        log.debug("[{}] Initialized consumer for queue: {}", queueKey, config);
    }

    protected ConsumerWrapper<M> createConsumerWrapper(C config) {
        if (config.isConsumerPerPartition()) {
            return new ConsumerPerPartitionWrapper();
        } else {
            return new SingleConsumerWrapper();
        }
    }

    public void update(C config) {
        addTask(new UpdateConfigTask(config));
    }

    public void update(Set<TopicPartitionInfo> partitions) {
        addTask(new UpdatePartitionsTask(partitions));
    }

    protected void addTask(ScQueueConsumerManagerTask todo) {
        if (stopped) {
            return;
        }
        tasks.add(todo);
        log.trace("[{}] Added task: {}", queueKey, todo);
        tryProcessTasks();
    }

    private void tryProcessTasks() {
        taskExecutor.submit(() -> {
            if (lock.tryLock()) {
                try {
                    C newConfig = null;
                    Set<TopicPartitionInfo> newPartitions = null;
                    while (!stopped) {
                        ScQueueConsumerManagerTask task = tasks.poll();
                        if (task == null) {
                            break;
                        }
                        log.trace("[{}] Processing task: {}", queueKey, task);

                        if (task instanceof UpdatePartitionsTask updatePartitionsTask) {
                            newPartitions = updatePartitionsTask.partitions();
                        } else if (task instanceof UpdateConfigTask updateConfigTask) {
                            newConfig = (C) updateConfigTask.config();
                        } else {
                            processTask(task);
                        }
                    }
                    if (stopped) {
                        return;
                    }
                    if (newConfig != null) {
                        doUpdate(newConfig);
                    }
                    if (newPartitions != null) {
                        doUpdate(newPartitions);
                    }
                } catch (Exception e) {
                    log.error("[{}] Failed to process tasks", queueKey, e);
                } finally {
                    lock.unlock();
                }
            } else {
                log.trace("[{}] Failed to acquire lock", queueKey);
                scheduler.schedule(this::tryProcessTasks, 1, TimeUnit.SECONDS);
            }
        });
    }

    protected void processTask(ScQueueConsumerManagerTask task) {
    }

    private void doUpdate(C newConfig) {
        log.info("[{}] Processing queue update: {}", queueKey, newConfig);
        var oldConfig = this.config;
        this.config = newConfig;
        if (log.isTraceEnabled()) {
            log.trace("[{}] Old queue configuration: {}", queueKey, oldConfig);
            log.trace("[{}] New queue configuration: {}", queueKey, newConfig);
        }

        if (oldConfig == null) {
            init(config);
        } else if (newConfig.isConsumerPerPartition() != oldConfig.isConsumerPerPartition()) {
            consumerWrapper.getConsumers().forEach(ScQueueConsumerTask::initiateStop);
            consumerWrapper.getConsumers().forEach(ScQueueConsumerTask::awaitCompletion);

            init(config);
            if (partitions != null) {
                doUpdate(partitions); // even if partitions number was changed, there can be no partition change event
            }
        } else {
            log.trace("[{}] Silently applied new config, because consumer-per-partition not changed", queueKey);
            // do nothing, because partitions change (if they changed) will be handled on PartitionChangeEvent,
            // and changes to other config values will be picked up by consumer on the fly,
            // and queue topic and name are immutable
        }
    }

    private void doUpdate(Set<TopicPartitionInfo> partitions) {
        this.partitions = partitions;
        consumerWrapper.updatePartitions(partitions);
    }

    private void launchConsumer(ScQueueConsumerTask<M> consumerTask) {
        log.info("[{}] Launching consumer", consumerTask.getKey());
        Future<?> consumerLoop = consumerExecutor.submit(() -> {
            SconnectThreadFactory.updateCurrentThreadName(consumerTask.getKey().toString());
            consumerLoop(consumerTask.getKey(), consumerTask.getConsumer());
            log.info("[{}] Consumer stopped", consumerTask.getKey());

            try {
                Runnable callback = consumerTask.getCallback();
                if (callback != null) {
                    callback.run();
                }
            } catch (Throwable t) {
                log.error("Failed to execute finish callback", t);
            }
        });
        consumerTask.setTask(consumerLoop);
    }

    private void consumerLoop(ConsumerKey consumerKey, ScQueueConsumer<M> consumer) {
        try {
            while (!stopped && !consumer.isStopped()) {
                try {
                    List<M> msgs = consumer.poll(config.getPollInterval());
                    if (msgs.isEmpty()) {
                        continue;
                    }
                    processMsgs(msgs, consumer, consumerKey, config);
                } catch (Exception e) {
                    if (!consumer.isStopped()) {
                        log.warn("Failed to process messages from queue", e);
                        try {
                            Thread.sleep(config.getPollInterval());
                        } catch (InterruptedException e2) {
                            log.trace("Failed to wait until the server has capacity to handle new requests", e2);
                        }
                    }
                }
            }
            if (consumer.isStopped()) {
                consumer.unsubscribe();
            }
        } catch (Throwable t) {
            log.error("Failure in consumer loop", t);
            if (uncaughtErrorHandler != null) {
                uncaughtErrorHandler.accept(t);
            }
            consumer.unsubscribe();
        }
    }

    protected void processMsgs(List<M> msgs, ScQueueConsumer<M> consumer, ConsumerKey consumerKey, C config) throws Exception {
        log.trace("Processing {} messages", msgs.size());
        msgPackProcessor.process(msgs, consumer, consumerKey, config);
        log.trace("Processed {} messages", msgs.size());
    }

    public void stop() {
        log.debug("[{}] Stopping consumers", queueKey);
        consumerWrapper.getConsumers().forEach(ScQueueConsumerTask::initiateStop);
        stopped = true;
    }

    public void awaitStop() {
        awaitStop(30);
    }

    private void awaitStop(int timeoutSec) {
        log.debug("[{}] Waiting for consumers to stop", queueKey);
        consumerWrapper.getConsumers().forEach(consumerTask -> consumerTask.awaitCompletion(timeoutSec));
        log.debug("[{}] Unsubscribed and stopped consumers", queueKey);
    }

    public interface MsgPackProcessor<M extends ScQueueMsg, C extends QueueConfig> {
        void process(List<M> msgs, ScQueueConsumer<M> consumer, ConsumerKey consumerKey, C config) throws Exception;
    }

    public interface ConsumerWrapper<M extends ScQueueMsg> {

        void updatePartitions(Set<TopicPartitionInfo> partitions);

        Collection<ScQueueConsumerTask<M>> getConsumers();

    }

    class ConsumerPerPartitionWrapper implements ConsumerWrapper<M> {

        private final Map<TopicPartitionInfo, ScQueueConsumerTask<M>> consumers = new HashMap<>();

        @Override
        public void updatePartitions(Set<TopicPartitionInfo> partitions) {
            Set<TopicPartitionInfo> addedPartitions = new HashSet<>(partitions);
            addedPartitions.removeAll(consumers.keySet());

            Set<TopicPartitionInfo> removedPartitions = new HashSet<>(consumers.keySet());
            removedPartitions.removeAll(partitions);

            log.info("[{}] Added partitions: {}, removed partitions: {}", queueKey, addedPartitions, removedPartitions);
            removePartitions(removedPartitions);
            addPartitions(addedPartitions, null, null);
        }

        protected void removePartitions(Set<TopicPartitionInfo> removedPartitions) {
            removedPartitions.forEach((tpi) -> Optional.ofNullable(consumers.get(tpi)).ifPresent(ScQueueConsumerTask::initiateStop));
            removedPartitions.forEach((tpi) -> Optional.ofNullable(consumers.remove(tpi)).ifPresent(ScQueueConsumerTask::awaitCompletion));
        }

        protected void addPartitions(Set<TopicPartitionInfo> partitions, Consumer<TopicPartitionInfo> onStop, Function<String, Long> startOffsetProvider) {
            partitions.forEach(tpi -> {
                ConsumerKey key = new ConsumerKey(queueKey, tpi);
                Runnable callback = onStop != null ? () -> onStop.accept(tpi) : null;

                ScQueueConsumerTask<M> consumer = new ScQueueConsumerTask<>(key, () -> {
                    ScQueueConsumer<M> queueConsumer = consumerCreator.apply(config, tpi);
                    if (startOffsetProvider != null && queueConsumer instanceof ScKafkaConsumerTemplate<M> kafkaConsumer) {
                        kafkaConsumer.setStartOffsetProvider(startOffsetProvider);
                    }
                    return queueConsumer;
                }, callback);
                consumers.put(tpi, consumer);
                consumer.subscribe(Set.of(tpi));
                launchConsumer(consumer);
            });
        }

        @Override
        public Collection<ScQueueConsumerTask<M>> getConsumers() {
            return consumers.values();
        }

    }

    class SingleConsumerWrapper implements ConsumerWrapper<M> {

        private ScQueueConsumerTask<M> consumer;

        @Override
        public void updatePartitions(Set<TopicPartitionInfo> partitions) {
            log.info("[{}] New partitions: {}", queueKey, partitions);
            if (partitions.isEmpty()) {
                if (consumer != null && consumer.isRunning()) {
                    consumer.initiateStop();
                    consumer.awaitCompletion();
                }
                consumer = null;
                return;
            }

            if (consumer == null) {
                consumer = new ScQueueConsumerTask<>(new ConsumerKey(queueKey, null), () -> consumerCreator.apply(config, null), null); // no partitionId passed
            }
            consumer.subscribe(partitions);
            if (!consumer.isRunning()) {
                launchConsumer(consumer);
            }
        }

        @Override
        public Collection<ScQueueConsumerTask<M>> getConsumers() {
            if (consumer == null) {
                return Collections.emptyList();
            }
            return List.of(consumer);
        }

    }

}
