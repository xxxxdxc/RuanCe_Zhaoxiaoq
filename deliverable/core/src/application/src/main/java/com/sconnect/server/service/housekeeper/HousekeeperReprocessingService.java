// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.housekeeper;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.gen.transport.TransportProtos.HousekeeperTaskProto;
import com.sconnect.server.gen.transport.TransportProtos.ToHousekeeperServiceMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.QueueConsumerManager;
import com.sconnect.server.queue.housekeeper.HousekeeperConfig;
import com.sconnect.server.queue.provider.ScCoreQueueFactory;
import com.sconnect.server.queue.util.AfterStartUp;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@ScCoreComponent
@Service
@Slf4j
public class HousekeeperReprocessingService {

    private final HousekeeperConfig config;
    private final HousekeeperService housekeeperService;
    private final QueueConsumerManager<ScProtoQueueMsg<ToHousekeeperServiceMsg>> consumer;
    private final ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> producer;
    private final TopicPartitionInfo submitTpi;

    private final ExecutorService consumerExecutor = Executors.newSingleThreadExecutor(SconnectThreadFactory.forName("housekeeper-reprocessing-consumer"));

    public HousekeeperReprocessingService(HousekeeperConfig config,
                                          @Lazy HousekeeperService housekeeperService,
                                          ScCoreQueueFactory queueFactory) {
        this.config = config;
        this.housekeeperService = housekeeperService;
        this.consumer = QueueConsumerManager.<ScProtoQueueMsg<ToHousekeeperServiceMsg>>builder()
                .name("Housekeeper reprocessing")
                .msgPackProcessor(this::processMsgs)
                .pollInterval(config.getPollInterval())
                .consumerCreator(queueFactory::createHousekeeperReprocessingMsgConsumer)
                .consumerExecutor(consumerExecutor)
                .build();
        this.producer = queueFactory.createHousekeeperReprocessingMsgProducer();
        this.submitTpi = TopicPartitionInfo.builder().topic(producer.getDefaultTopic()).build();
    }

    @AfterStartUp(order = AfterStartUp.REGULAR_SERVICE)
    public void afterStartUp() {
        consumer.subscribe(); // Kafka topic for tasks reprocessing has only 1 partition, so only one SConnect Core will reprocess tasks
        consumer.launch();
    }

    private void processMsgs(List<ScProtoQueueMsg<ToHousekeeperServiceMsg>> msgs, ScQueueConsumer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> consumer) throws Exception {
        Thread.sleep(config.getTaskReprocessingDelay());

        for (ScProtoQueueMsg<ToHousekeeperServiceMsg> msg : msgs) {
            log.trace("Reprocessing task: {}", msg);
            try {
                housekeeperService.processTask(msg.getValue());
            } catch (InterruptedException e) {
                return;
            } catch (Throwable e) {
                log.error("Unexpected error during message reprocessing [{}]", msg, e);
                submitForReprocessing(msg.getValue(), e);
            }
        }
        consumer.commit();
    }

    public void submitForReprocessing(ToHousekeeperServiceMsg msg, Throwable error) {
        HousekeeperTaskProto task = msg.getTask();
        Set<String> errors = new LinkedHashSet<>(task.getErrorsList());
        errors.add(StringUtils.truncate(ExceptionUtils.getStackTrace(error), 1024));
        msg = msg.toBuilder()
                .setTask(task.toBuilder()
                        .setAttempt(task.getAttempt() + 1)
                        .clearErrors().addAllErrors(errors)
                        .build())
                .build();

        log.trace("Submitting for reprocessing: {}", msg);
        producer.send(submitTpi, new ScProtoQueueMsg<>(UUID.randomUUID(), msg), null);
    }

    @PreDestroy
    private void stop() {
        consumer.stop();
        consumerExecutor.shutdownNow();
        log.info("Stopped Housekeeper reprocessing service");
    }

}
