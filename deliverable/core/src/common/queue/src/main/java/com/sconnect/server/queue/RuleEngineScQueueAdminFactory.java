// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.sconnect.server.queue.kafka.ScKafkaAdmin;
import com.sconnect.server.queue.kafka.ScKafkaSettings;
import com.sconnect.server.queue.kafka.ScKafkaTopicConfigs;

@Configuration
public class RuleEngineScQueueAdminFactory {

    @Autowired(required = false)
    private ScKafkaTopicConfigs kafkaTopicConfigs;
    @Autowired(required = false)
    private ScKafkaSettings kafkaSettings;

    @ConditionalOnExpression("'${queue.type:null}'=='kafka'")
    @Bean
    public ScQueueAdmin createKafkaAdmin() {
        return new ScKafkaAdmin(kafkaSettings, kafkaTopicConfigs.getRuleEngineConfigs());
    }

    @ConditionalOnExpression("'${queue.type:null}'=='in-memory'")
    @Bean
    public ScQueueAdmin createInMemoryAdmin() {
        return new ScQueueAdmin() {

            @Override
            public void createTopicIfNotExists(String topic, String properties, boolean force) {
            }

            @Override
            public void deleteTopic(String topic) {
            }

            @Override
            public void destroy() {
            }
        };
    }
}