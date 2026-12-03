// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.cloud;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.SettableFuture;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.TimePageLink;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.dao.cloud.CloudEventService;
import com.sconnect.server.dao.edge.stats.CloudStatsCounterService;
import com.sconnect.server.dao.edge.stats.CloudStatsKey;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.provider.ScCloudEventProvider;

import java.util.UUID;
import java.util.concurrent.ExecutionException;

import static com.sconnect.server.gen.transport.TransportProtos.ToCloudEventMsg;

@Slf4j
@Service
@Primary
@AllArgsConstructor
@ConditionalOnExpression("'${queue.type:null}'=='kafka'")
public class KafkaCloudEventService implements CloudEventService {

    private final CloudStatsCounterService statsCounterService;
    private final ScCloudEventProvider scCloudEventProvider;
    private final DataValidator<CloudEvent> cloudEventValidator;

    @Override
    public void saveCloudEvent(TenantId tenantId, CloudEventType cloudEventType,
                               EdgeEventActionType cloudEventAction, EntityId entityId,
                               JsonNode entityBody, EntityGroupId entityGroupId) throws ExecutionException, InterruptedException {

        saveCloudEventAsync(tenantId, cloudEventType, cloudEventAction, entityId, entityBody, entityGroupId).get();
    }

    @Override
    public ListenableFuture<Void> saveCloudEventAsync(TenantId tenantId, CloudEventType cloudEventType,
                                                      EdgeEventActionType cloudEventAction, EntityId entityId,
                                                      JsonNode entityBody, EntityGroupId entityGroupId) {
        CloudEvent cloudEvent = new CloudEvent(
                tenantId,
                cloudEventAction,
                entityId != null ? entityId.getId() : null,
                cloudEventType,
                entityBody,
                entityGroupId != null ? entityGroupId.getId() : null
        );
        return saveAsync(cloudEvent);
    }

    @Override
    public ListenableFuture<Void> saveAsync(CloudEvent cloudEvent) {
        return saveCloudEventToTopic(cloudEvent, scCloudEventProvider.getCloudEventMsgProducer());
    }

    @Override
    public ListenableFuture<Void> saveTsKvAsync(CloudEvent cloudEvent) {
        return saveCloudEventToTopic(cloudEvent, scCloudEventProvider.getCloudEventTSMsgProducer());
    }

    private ListenableFuture<Void> saveCloudEventToTopic(CloudEvent cloudEvent, ScQueueProducer<ScProtoQueueMsg<ToCloudEventMsg>> producer) {
        cloudEventValidator.validate(cloudEvent, CloudEvent::getTenantId);
        log.trace("Save cloud event {}", cloudEvent);
        SettableFuture<Void> futureToSet = SettableFuture.create();
        saveCloudEventToTopic(cloudEvent, producer, new ScQueueCallback() {
            @Override
            public void onSuccess(ScQueueMsgMetadata metadata) {
                statsCounterService.recordEvent(CloudStatsKey.UPLINK_MSGS_ADDED, cloudEvent.getTenantId(), 1);
                futureToSet.set(null);
            }

            @Override
            public void onFailure(Throwable t) {
                log.error("Failed to send cloud event", t);
                futureToSet.setException(t);
            }
        });
        return futureToSet;
    }

    private void saveCloudEventToTopic(CloudEvent cloudEvent, ScQueueProducer<ScProtoQueueMsg<ToCloudEventMsg>> producer, ScQueueCallback callback) {
        TopicPartitionInfo tpi = TopicPartitionInfo.builder().topic(producer.getDefaultTopic()).build();

        ToCloudEventMsg toCloudEventMsg = ToCloudEventMsg.newBuilder()
                .setCloudEventMsg(ProtoUtils.toProto(cloudEvent))
                .build();

        producer.send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), toCloudEventMsg), callback);
    }

    @Override
    public PageData<CloudEvent> findCloudEvents(TenantId tenantId, Long seqIdStart, Long seqIdEnd, TimePageLink pageLink) {
        throw new RuntimeException("Not implemented!");
    }

    @Override
    public PageData<CloudEvent> findTsKvCloudEvents(TenantId tenantId, Long seqIdStart, Long seqIdEnd, TimePageLink pageLink) {
        throw new RuntimeException("Not implemented!");
    }

}
