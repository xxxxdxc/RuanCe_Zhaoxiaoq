// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.queue.provider;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.ToScReportNotificationMsg;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.kafka.ScKafkaAdmin;
import com.sconnect.server.queue.kafka.ScKafkaConsumerStatsService;
import com.sconnect.server.queue.kafka.ScKafkaConsumerTemplate;
import com.sconnect.server.queue.kafka.ScKafkaSettings;
import com.sconnect.server.queue.kafka.ScKafkaTopicConfigs;
import com.sconnect.server.queue.util.ScReportComponent;

@Component
@ScReportComponent
@ConditionalOnExpression("'${queue.type:null}'=='kafka'")
@Slf4j
public class KafkaScReportQueueFactory implements ScReportQueueFactory {

    private final ScKafkaSettings kafkaSettings;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScKafkaConsumerStatsService consumerStatsService;
    private final TopicService topicService;

    private final ScQueueAdmin notificationAdmin;

    public KafkaScReportQueueFactory(ScKafkaSettings kafkaSettings,
                                     ScServiceInfoProvider serviceInfoProvider,
                                     ScKafkaConsumerStatsService consumerStatsService,
                                     ScKafkaTopicConfigs kafkaTopicConfigs,
                                     TopicService topicService) {
        this.kafkaSettings = kafkaSettings;
        this.serviceInfoProvider = serviceInfoProvider;
        this.consumerStatsService = consumerStatsService;
        this.topicService = topicService;
        this.notificationAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getNotificationsConfigs());
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToScReportNotificationMsg>> createScReportNotificationsConsumer() {
        return ScKafkaConsumerTemplate.<ScProtoQueueMsg<TransportProtos.ToScReportNotificationMsg>>builder()
                .settings(kafkaSettings)
                .topic(topicService.getNotificationsTopic(ServiceType.SC_REPORT, serviceInfoProvider.getServiceId()).getFullTopicName())
                .clientId("sc-report-notifications-consumer-" + serviceInfoProvider.getServiceId())
                .groupId(topicService.buildTopicName("sc-report-notifications-consumer-group-" + serviceInfoProvider.getServiceId()))
                .decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToScReportNotificationMsg.parseFrom(msg.getData()), msg.getHeaders()))
                .admin(notificationAdmin)
                .statsService(consumerStatsService)
                .build();
    }

}
