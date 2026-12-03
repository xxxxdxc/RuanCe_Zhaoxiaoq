// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.kafka;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.sconnect.server.queue.util.ScKafkaComponent;

@Component
@ScKafkaComponent
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class ScKafkaConsumerStatisticConfig {
    @Value("${queue.kafka.consumer-stats.enabled:true}")
    private Boolean enabled;
    @Value("${queue.kafka.consumer-stats.print-interval-ms:60000}")
    private Long printIntervalMs;
    @Value("${queue.kafka.consumer-stats.kafka-response-timeout-ms:1000}")
    private Long kafkaResponseTimeoutMs;
}
