// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edgequery;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.edgequery.EdgeQueryConfig;
import com.sconnect.server.queue.kafka.KafkaAdmin;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@ConditionalOnExpression("'${queue.edgeQuery.sync.enabled:true}' == 'true' && '${queue.type:null}' == 'kafka'")
public class KafkaEdgeQuerySyncService extends EdgeQuerySyncService {

    private final boolean syncNeeded;

    public KafkaEdgeQuerySyncService(KafkaAdmin kafkaAdmin, TopicService topicService, EdgeQueryConfig edgeQueryConfig) {
        this.syncNeeded = kafkaAdmin.areAllTopicsEmpty(IntStream.range(0, edgeQueryConfig.getPartitions())
                .mapToObj(partition -> TopicPartitionInfo.builder()
                        .topic(topicService.buildTopicName(edgeQueryConfig.getEventsTopic()))
                        .partition(partition)
                        .build().getFullTopicName())
                .collect(Collectors.toSet()));
    }

    @Override
    public boolean isSyncNeeded() {
        return syncNeeded;
    }

}
