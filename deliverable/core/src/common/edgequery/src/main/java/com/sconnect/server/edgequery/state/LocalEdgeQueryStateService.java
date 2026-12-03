// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.state;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.EdgeQueryEventType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.edgequery.processor.EdgeQueryProcessor;
import com.sconnect.server.edgequery.util.EdgeQueryRocksDb;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.PartitionedQueueConsumerManager;
import com.sconnect.server.queue.discovery.DiscoveryService;
import com.sconnect.server.queue.edgequery.InMemoryEdgeQueryComponent;

import java.util.List;
import java.util.Set;

import static com.sconnect.server.common.msg.queue.TopicPartitionInfo.withTopic;

@Service
@RequiredArgsConstructor
@InMemoryEdgeQueryComponent
@Slf4j
public class LocalEdgeQueryStateService implements EdgeQueryStateService {

    private final EdgeQueryRocksDb db;
    private final DiscoveryService discoveryService;
    @Autowired @Lazy
    private EdgeQueryProcessor processor;

    private PartitionedQueueConsumerManager<ScProtoQueueMsg<ToEdgeQueryMsg>> eventConsumer;
    private List<PartitionedQueueConsumerManager<?>> otherConsumers;

    private boolean ready = false;

    @Override
    public void init(PartitionedQueueConsumerManager<ScProtoQueueMsg<ToEdgeQueryMsg>> eventConsumer, List<PartitionedQueueConsumerManager<?>> otherConsumers) {
        this.eventConsumer = eventConsumer;
        this.otherConsumers = otherConsumers;
    }

    @Override
    public void process(Set<TopicPartitionInfo> partitions) {
        if (!ready) {
            db.forEach((key, value) -> {
                try {
                    ToEdgeQueryMsg edgeQueryMsg = ToEdgeQueryMsg.parseFrom(value);
                    log.trace("[{}] Restored msg from RocksDB: {}", key, edgeQueryMsg);
                    processor.process(edgeQueryMsg, false);
                } catch (Exception e) {
                    log.error("[{}] Failed to restore value", key, e);
                }
            });
            log.info("Restore completed");
        }
        ready = true;
        discoveryService.setReady(true);

        eventConsumer.update(withTopic(partitions, eventConsumer.getTopic()));
        for (PartitionedQueueConsumerManager<?> consumer : otherConsumers) {
            consumer.update(withTopic(partitions, consumer.getTopic()));
        }
    }

    @Override
    public void save(TenantId tenantId, ObjectType type, String key, EdgeQueryEventType eventType, ToEdgeQueryMsg msg) {
        log.trace("Save to RocksDB: {} {} {} {}", tenantId, type, key, msg);
        try {
            if (eventType == EdgeQueryEventType.DELETED) {
                db.delete(key);
            } else {
                db.put(key, msg.toByteArray());
            }
        } catch (Exception e) {
            log.error("[{}] Failed to save event {}", key, msg, e);
        }
    }

    @Override
    public boolean isReady() {
        return ready;
    }

    @Override
    public void stop() {
    }

}
