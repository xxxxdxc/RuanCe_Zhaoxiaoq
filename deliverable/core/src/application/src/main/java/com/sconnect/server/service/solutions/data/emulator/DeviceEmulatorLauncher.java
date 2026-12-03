// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.solutions.data.emulator;

import com.google.common.util.concurrent.FutureCallback;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.checkerframework.checker.nullness.qual.Nullable;
import com.sconnect.rule.engine.api.AttributesSaveRequest;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.kv.LongDataEntry;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;
import com.sconnect.server.service.solutions.data.definition.EmulatorDefinition;
import com.sconnect.server.service.state.DefaultDeviceStateService;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.UUID;
import java.util.concurrent.ExecutorService;

@Slf4j
public class DeviceEmulatorLauncher extends AbstractEmulatorLauncher<Device> {

    @Builder
    public DeviceEmulatorLauncher(Device entity,
                                  EmulatorDefinition emulatorDefinition,
                                  ExecutorService oldTelemetryExecutor,
                                  ScClusterService scClusterService,
                                  PartitionService partitionService,
                                  ScQueueProducerProvider scQueueProducerProvider,
                                  ScServiceInfoProvider serviceInfoProvider,
                                  TelemetrySubscriptionService tsSubService) throws Exception {
        super(entity, emulatorDefinition, oldTelemetryExecutor, scClusterService, partitionService, scQueueProducerProvider, serviceInfoProvider, tsSubService);
    }

    @Override
    protected void postProcessEntity(Device entity) {
        if (this.emulatorDefinition.getActivityPeriodInMillis() > 0) {
            tsSubService.saveAttributes(AttributesSaveRequest.builder()
                    .tenantId(entity.getTenantId())
                    .entityId(entity.getId())
                    .scope(AttributeScope.SERVER_SCOPE)
                    .entry(new LongDataEntry(DefaultDeviceStateService.INACTIVITY_TIMEOUT, this.emulatorDefinition.getActivityPeriodInMillis()))
                    .callback(new FutureCallback<>() {
                        @Override
                        public void onSuccess(@Nullable Void unused) {
                            TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, entity.getTenantId(), entity.getId());
                            UUID sessionId = UUID.randomUUID();
                            TransportProtos.TransportToDeviceActorMsg msg = TransportProtos.TransportToDeviceActorMsg.newBuilder()
                                    .setSessionInfo(ProtoUtils.toSessionInfo(sessionId, serviceInfoProvider.getServiceId(), entity))
                                    .setSubscriptionInfo(TransportProtos.SubscriptionInfoProto.newBuilder().setLastActivityTime(System.currentTimeMillis()).build())
                                    .build();
                            scQueueProducerProvider.getScCoreMsgProducer().send(tpi,
                                    new ScProtoQueueMsg<>(entity.getUuidId(),
                                            TransportProtos.ToCoreMsg.newBuilder().setToDeviceActorMsg(msg).build()), EMPTY_CALLBACK
                            );
                        }

                        @Override
                        public void onFailure(Throwable throwable) {
                        }
                    })
                    .build());
        }
    }

}
