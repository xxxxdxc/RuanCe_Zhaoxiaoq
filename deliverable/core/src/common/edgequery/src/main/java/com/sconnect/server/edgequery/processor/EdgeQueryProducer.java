// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.processor;

import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.common.errors.RecordTooLargeException;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.edgequery.state.EdgeQueryPartitionService;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.kafka.ScKafkaProducerTemplate;

@Slf4j
@Builder
@RequiredArgsConstructor
public class EdgeQueryProducer {

    private final ScQueueProducer<ScProtoQueueMsg<ToEdgeQueryMsg>> producer;
    private final EdgeQueryPartitionService partitionService;

    public void send(TenantId tenantId, ObjectType type, String key, ToEdgeQueryMsg msg) {
        TopicPartitionInfo tpi = TopicPartitionInfo.builder()
                .topic(producer.getDefaultTopic())
                .partition(partitionService.resolvePartition(tenantId, key))
                .build();
        ScQueueCallback callback = new ScQueueCallback() {
            @Override
            public void onSuccess(ScQueueMsgMetadata metadata) {
                log.trace("[{}][{}][{}] Published msg to {}: {}", tenantId, type, key, tpi, msg);
            }

            @Override
            public void onFailure(Throwable t) {
                if (t instanceof RecordTooLargeException) {
                    if (!log.isDebugEnabled()) {
                        log.warn("[{}][{}][{}] Failed to publish msg to {}", tenantId, type, key, tpi, t); // not logging the whole message
                        return;
                    }
                }
                log.warn("[{}][{}][{}] Failed to publish msg to {}: {}", tenantId, type, key, tpi, msg, t);
            }
        };
        if (producer instanceof ScKafkaProducerTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>> kafkaProducer) {
            kafkaProducer.send(tpi, key, new ScProtoQueueMsg<>(null, msg), callback); // specifying custom key for compaction
        } else {
            producer.send(tpi, new ScProtoQueueMsg<>(null, msg), callback);
        }
    }

    public void stop() {
        producer.stop();
    }

}
