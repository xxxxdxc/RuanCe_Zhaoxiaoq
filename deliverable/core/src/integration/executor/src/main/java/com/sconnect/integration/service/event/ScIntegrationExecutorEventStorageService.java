// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service.event;

import com.google.protobuf.ByteString;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.EventUtil;
import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.integration.api.IntegrationStatistics;
import com.sconnect.integration.service.api.IntegrationApiService;
import com.sconnect.server.common.data.JavaSerDesUtil;
import com.sconnect.server.common.data.event.LifecycleEvent;
import com.sconnect.server.common.data.event.StatisticsEvent;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.BasicTsKvEntry;
import com.sconnect.server.common.data.kv.LongDataEntry;
import com.sconnect.server.common.data.kv.StringDataEntry;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.util.KvProtoUtil;
import com.sconnect.server.gen.integration.ScEventSource;
import com.sconnect.server.gen.integration.ScIntegrationEventProto;
import com.sconnect.server.gen.integration.ScIntegrationTsDataProto;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.service.integration.EventStorageService;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScIntegrationExecutorEventStorageService implements EventStorageService {

    private static final IntegrationCallback<Void> EMPTY_CALLBACK = new IntegrationCallback<>() {
        @Override
        public void onSuccess(Void msg) {

        }

        @Override
        public void onError(Throwable e) {

        }
    };
    private final ScServiceInfoProvider serviceInfoProvider;
    private final IntegrationApiService apiService;

    @Override
    public void persistLifecycleEvent(TenantId tenantId, EntityId entityId, ComponentLifecycleEvent lcEvent, Exception e) {
        ScEventSource eventSource;
        switch (entityId.getEntityType()) {
            case INTEGRATION:
                eventSource = ScEventSource.INTEGRATION;
                break;
            case CONVERTER:
                //We don't care is it up or down link converter during processing of the message on sc-core side.
                eventSource = ScEventSource.UPLINK_CONVERTER;
                break;
            case DEVICE:
                eventSource = ScEventSource.DEVICE;
                break;
            default:
                throw new IllegalArgumentException("Unsupported event type: " + entityId.getEntityType());
        }

        var event = LifecycleEvent.builder()
                .tenantId(tenantId)
                .entityId(entityId.getId())
                .serviceId(serviceInfoProvider.getServiceId())
                .lcEventType(lcEvent.name());
        if (e != null) {
            event.success(false).error(EventUtil.toString(e));
        } else {
            event.success(true);
        }

        var builder = ScIntegrationEventProto.newBuilder().setSource(eventSource)
                .setEvent(ByteString.copyFrom(JavaSerDesUtil.encode(event.build())));
        builder.setTenantIdMSB(tenantId.getId().getMostSignificantBits());
        builder.setTenantIdLSB(tenantId.getId().getLeastSignificantBits());
        builder.setEventSourceIdMSB(entityId.getId().getMostSignificantBits());
        builder.setEventSourceIdLSB(entityId.getId().getLeastSignificantBits());

        apiService.sendEventData(tenantId, entityId, builder.build(), EMPTY_CALLBACK);
    }

    @Override
    public void persistStatistics(TenantId tenantId, IntegrationId id, long ts, IntegrationStatistics statistics, ComponentLifecycleEvent currentState) {
        String serviceId = serviceInfoProvider.getServiceId();

        var builder = ScIntegrationEventProto.newBuilder()
                .setSource(ScEventSource.INTEGRATION)
                .setEvent(ByteString.copyFrom(JavaSerDesUtil.encode(StatisticsEvent.builder()
                        .tenantId(tenantId)
                        .entityId(id.getId())
                        .serviceId(serviceInfoProvider.getServiceId())
                        .messagesProcessed(statistics.getMessagesProcessed())
                        .errorsOccurred(statistics.getErrorsOccurred())
                        .build())));
        builder.setTenantIdMSB(tenantId.getId().getMostSignificantBits());
        builder.setTenantIdLSB(tenantId.getId().getLeastSignificantBits());
        builder.setEventSourceIdMSB(id.getId().getMostSignificantBits());
        builder.setEventSourceIdLSB(id.getId().getLeastSignificantBits());

        apiService.sendEventData(tenantId, id, builder.build(), EMPTY_CALLBACK);


        List<TsKvEntry> statsTs = new ArrayList<>();
        statsTs.add(new BasicTsKvEntry(ts, new LongDataEntry(serviceId + "_messagesCount", statistics.getMessagesProcessed())));
        statsTs.add(new BasicTsKvEntry(ts, new LongDataEntry(serviceId + "_errorsCount", statistics.getErrorsOccurred())));
        statsTs.add(new BasicTsKvEntry(ts, new StringDataEntry(serviceId + "_state", currentState != null ? currentState.name() : "N/A")));

        apiService.sendTsData(tenantId, id, ScIntegrationTsDataProto.newBuilder()
                .setSource(ScEventSource.INTEGRATION)
                .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setEntityIdMSB(id.getId().getMostSignificantBits())
                .setEntityIdLSB(id.getId().getLeastSignificantBits())
                .addAllTsData(KvProtoUtil.toTsKvProtoList(statsTs)).build(), new IntegrationCallback<>() {
            @Override
            public void onSuccess(Void msg) {
                log.trace("[{}] Pushed integration statistics telemetry: {}", id, statistics);
            }

            @Override
            public void onError(Throwable e) {
                log.warn("[{}] Failed to push integration statistics telemetry: {}", id, statistics, e);
            }
        });
    }
}
