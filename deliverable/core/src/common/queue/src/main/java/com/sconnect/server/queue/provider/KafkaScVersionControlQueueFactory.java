// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.provider;

import jakarta.annotation.PreDestroy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToHousekeeperServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToUsageStatsServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToVersionControlServiceMsg;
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
import com.sconnect.server.queue.settings.ScQueueCoreSettings;
import com.sconnect.server.queue.settings.ScQueueVersionControlSettings;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Component
@ConditionalOnExpression("'${queue.type:null}'=='kafka' && '${service.type:null}'=='" + ScServiceTypes.VERSION_CONTROL_EXECUTOR + "'")
public class KafkaScVersionControlQueueFactory implements ScVersionControlQueueFactory {

    private final ScKafkaSettings kafkaSettings;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScQueueCoreSettings coreSettings;
    private final ScQueueVersionControlSettings vcSettings;
    private final ScKafkaConsumerStatsService consumerStatsService;
    private final TopicService topicService;

    private final ScQueueAdmin coreAdmin;
    private final ScQueueAdmin vcAdmin;
    private final ScQueueAdmin notificationAdmin;
    private final ScQueueAdmin housekeeperAdmin;

    public KafkaScVersionControlQueueFactory(ScKafkaSettings kafkaSettings,
                                             ScServiceInfoProvider serviceInfoProvider,
                                             ScQueueCoreSettings coreSettings,
                                             ScQueueVersionControlSettings vcSettings,
                                             ScKafkaConsumerStatsService consumerStatsService,
                                             ScKafkaTopicConfigs kafkaTopicConfigs,
                                             TopicService topicService) {
        this.kafkaSettings = kafkaSettings;
        this.serviceInfoProvider = serviceInfoProvider;
        this.coreSettings = coreSettings;
        this.vcSettings = vcSettings;
        this.consumerStatsService = consumerStatsService;
        this.topicService = topicService;

        this.coreAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getCoreConfigs());
        this.vcAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getVcConfigs());
        this.notificationAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getNotificationsConfigs());
        this.housekeeperAdmin = new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getHousekeeperConfigs());
    }


    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> createScCoreNotificationsMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToCoreNotificationMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-versioncontrol-to-core-notifications-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getTopic()));
        requestBuilder.admin(notificationAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<ToVersionControlServiceMsg>> createToVersionControlMsgConsumer() {
        ScKafkaConsumerTemplate.ScKafkaConsumerTemplateBuilder<ScProtoQueueMsg<ToVersionControlServiceMsg>> consumerBuilder = ScKafkaConsumerTemplate.builder();
        consumerBuilder.settings(kafkaSettings);
        consumerBuilder.topic(topicService.buildTopicName(vcSettings.getTopic()));
        consumerBuilder.clientId("sc-versioncontrol-consumer-" + serviceInfoProvider.getServiceId());
        consumerBuilder.groupId(topicService.buildTopicName("sc-versioncontrol-node"));
        consumerBuilder.decoder(msg -> new ScProtoQueueMsg<>(msg.getKey(), ToVersionControlServiceMsg.parseFrom(msg.getData()), msg.getHeaders()));
        consumerBuilder.admin(vcAdmin);
        consumerBuilder.statsService(consumerStatsService);
        return consumerBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> createToUsageStatsServiceMsgProducer() {
        ScKafkaProducerTemplate.ScKafkaProducerTemplateBuilder<ScProtoQueueMsg<ToUsageStatsServiceMsg>> requestBuilder = ScKafkaProducerTemplate.builder();
        requestBuilder.settings(kafkaSettings);
        requestBuilder.clientId("sc-versioncontrol-us-producer-" + serviceInfoProvider.getServiceId());
        requestBuilder.defaultTopic(topicService.buildTopicName(coreSettings.getUsageStatsTopic()));
        requestBuilder.admin(coreAdmin);
        return requestBuilder.build();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> createHousekeeperMsgProducer() {
        return ScKafkaProducerTemplate.<ScProtoQueueMsg<ToHousekeeperServiceMsg>>builder()
                .settings(kafkaSettings)
                .clientId("sc-versioncontrol-housekeeper-producer-" + serviceInfoProvider.getServiceId())
                .defaultTopic(topicService.buildTopicName(coreSettings.getHousekeeperTopic()))
                .admin(housekeeperAdmin)
                .build();
    }

    @PreDestroy
    private void destroy() {
        if (coreAdmin != null) {
            coreAdmin.destroy();
        }
        if (vcAdmin != null) {
            vcAdmin.destroy();
        }
        if (notificationAdmin != null) {
            notificationAdmin.destroy();
        }
    }
}
