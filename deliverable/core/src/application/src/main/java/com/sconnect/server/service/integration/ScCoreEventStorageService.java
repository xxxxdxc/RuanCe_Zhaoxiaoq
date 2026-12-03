// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.google.common.util.concurrent.FutureCallback;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.integration.api.IntegrationStatistics;
import com.sconnect.rule.engine.api.TimeseriesSaveRequest;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.common.data.event.StatisticsEvent;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.BasicTsKvEntry;
import com.sconnect.server.common.data.kv.LongDataEntry;
import com.sconnect.server.common.data.kv.StringDataEntry;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.dao.event.EventService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.ArrayList;
import java.util.List;

@ScCoreComponent
@Service
@RequiredArgsConstructor
@Slf4j
public class ScCoreEventStorageService implements EventStorageService {

    private final ScServiceInfoProvider serviceInfoProvider;
    private final ActorSystemContext actorSystemContext;
    private final TelemetrySubscriptionService telemetrySubscriptionService;
    private final EventService eventService;

    @Override
    public void persistLifecycleEvent(TenantId tenantId, EntityId entityId, ComponentLifecycleEvent lcEvent, Exception e) {
        actorSystemContext.persistLifecycleEvent(tenantId, entityId, lcEvent, e);
    }

    @Override
    public void persistStatistics(TenantId tenantId, IntegrationId id, long ts, IntegrationStatistics statistics, ComponentLifecycleEvent currentState) {
        String serviceId = serviceInfoProvider.getServiceId();

        eventService.saveAsync(StatisticsEvent.builder()
                .tenantId(tenantId)
                .entityId(id.getId())
                .serviceId(serviceInfoProvider.getServiceId())
                .messagesProcessed(statistics.getMessagesProcessed())
                .errorsOccurred(statistics.getErrorsOccurred())
                .build());

        List<TsKvEntry> statsTs = new ArrayList<>();
        statsTs.add(new BasicTsKvEntry(ts, new LongDataEntry(serviceId + "_messagesCount", statistics.getMessagesProcessed())));
        statsTs.add(new BasicTsKvEntry(ts, new LongDataEntry(serviceId + "_errorsCount", statistics.getErrorsOccurred())));
        statsTs.add(new BasicTsKvEntry(ts, new StringDataEntry(serviceId + "_state", currentState != null ? currentState.name() : "N/A")));
        telemetrySubscriptionService.saveTimeseriesInternal(TimeseriesSaveRequest.builder()
                .tenantId(tenantId)
                .entityId(id)
                .entries(statsTs)
                .callback(new FutureCallback<>() {
                    @Override
                    public void onSuccess(Void result) {
                        log.trace("[{}] Persisted statistics telemetry: {}", id, statistics);
                    }

                    @Override
                    public void onFailure(Throwable t) {
                        log.warn("[{}] Failed to persist statistics telemetry: {}", id, statistics, t);
                    }
                })
                .build());
    }

}
