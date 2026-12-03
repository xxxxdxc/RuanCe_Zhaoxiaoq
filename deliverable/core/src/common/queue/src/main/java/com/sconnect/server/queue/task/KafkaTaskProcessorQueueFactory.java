// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.task;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.gen.transport.TransportProtos.JobStatsMsg;
import com.sconnect.server.gen.transport.TransportProtos.TaskProto;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.kafka.ScKafkaAdmin;
import com.sconnect.server.queue.kafka.ScKafkaConsumerStatsService;
import com.sconnect.server.queue.kafka.ScKafkaConsumerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaProducerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaSettings;
import com.sconnect.server.queue.kafka.ScKafkaTopicConfigs;
import com.sconnect.server.queue.settings.TasksQueueConfig;

@Component
@ConditionalOnExpression("'${queue.type:null}'=='kafka'")
public class KafkaTaskProcessorQueueFactory implements TaskProcessorQueueFactory {

    private final TopicService topicService;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final TasksQueueConfig tasksQueueConfig;
    private final ScKafkaSettings kafkaSettings;
    private final ScKafkaConsumerStatsService consumerStatsService;

    private final ScQueueAdmin tasksAdmin;

    public KafkaTaskProcessorQueueFactory(TopicService topicService,
                                          ScServiceInfoProvider serviceInfoProvider,
                                          TasksQueueConfig tasksQueueConfig,
                                          ScKafkaSettings kafkaSettings,
                                          ScKafkaConsumerStatsService consumerStatsService,
                                          ScKafkaTopicConfigs kafkaTopicConfigs) {
        this.topicService = topicService;
        this.serviceInfoProvider = serviceInfoProvider;
        this.tasksQueueConfig = tasksQueueConfig;
        this.kafkaSettings = kafkaSettings;
        this.consumerStatsService = consumerStatsService;
        this.tasksAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getTasksConfigs());
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TaskProto>> createTaskConsumer(JobType jobType) {
        return ScKafkaConsumerTemplate.<ScProtoQueueMsg<TaskProto>>builder()
                .settings(kafkaSettings)
                .topic(topicService.buildTopicName(jobType.getTasksTopic()))
                .clientId(jobType.name().toLowerCase() + "-task-consumer-" + serviceInfoProvider.getServiceId())
                .groupId(topicService.buildTopicName(jobType.name().toLowerCase() + "-task-consumer-group"))
                .decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), TaskProto.parseFrom(msg.getData()), msg.getHeaders()))
                .admin(tasksAdmin)
                .statsService(consumerStatsService)
                .build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<JobStatsMsg>> createJobStatsProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<JobStatsMsg>>builder()
                .clientId("job-stats-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(tasksQueueConfig.getStatsTopic()))
                .settings(kafkaSettings)
                .admin(tasksAdmin)
                .build();
    }

}
