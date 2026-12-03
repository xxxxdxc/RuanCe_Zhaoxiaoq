// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.task;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.gen.transport.TransportProtos.TaskProto;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.kafka.ScKafkaAdmin;
import com.sconnect.server.queue.kafka.ScKafkaProducerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaSettings;
import com.sconnect.server.queue.kafka.ScKafkaTopicConfigs;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Component
@ConditionalOnExpression("'${queue.type:null}' == 'kafka' && ('${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' || " +
                         "'${service.type:null}'=='" + ScServiceTypes.CORE + "' || '${service.type:null}'=='" + ScServiceTypes.RULE_ENGINE + "')")
public class KafkaTaskProducerQueueFactory implements TaskProducerQueueFactory {

    private final TopicService topicService;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScKafkaSettings kafkaSettings;
    private final ScQueueAdmin tasksAdmin;

    KafkaTaskProducerQueueFactory(TopicService topicService,
                                  ScServiceInfoProvider serviceInfoProvider,
                                  ScKafkaSettings kafkaSettings,
                                  ScKafkaTopicConfigs kafkaTopicConfigs) {
        this.topicService = topicService;
        this.kafkaSettings = kafkaSettings;
        this.serviceInfoProvider = serviceInfoProvider;
        this.tasksAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getTasksConfigs());
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TaskProto>> createTaskProducer(JobType jobType) {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<TaskProto>>builder()
                .clientId(jobType.name().toLowerCase() + "-task-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(jobType.getTasksTopic()))
                .settings(kafkaSettings)
                .admin(tasksAdmin)
                .build();
    }

}
