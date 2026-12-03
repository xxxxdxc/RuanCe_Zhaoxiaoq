// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edge.stats;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeSettings;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.BasicTsKvEntry;
import com.sconnect.server.common.data.kv.LongDataEntry;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.dao.cloud.CloudEventService;
import com.sconnect.server.dao.cloud.EdgeSettingsService;
import com.sconnect.server.dao.edge.stats.CloudStatsCounterService;
import com.sconnect.server.dao.edge.stats.CloudStatsKey;
import com.sconnect.server.dao.edge.stats.MsgCounters;
import com.sconnect.server.dao.timeseries.TimeseriesService;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.kafka.KafkaAdmin;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static com.sconnect.server.dao.edge.stats.CloudStatsKey.UPLINK_MSGS_ADDED;
import static com.sconnect.server.dao.edge.stats.CloudStatsKey.UPLINK_MSGS_LAG;
import static com.sconnect.server.dao.edge.stats.CloudStatsKey.UPLINK_MSGS_PERMANENTLY_FAILED;
import static com.sconnect.server.dao.edge.stats.CloudStatsKey.UPLINK_MSGS_PUSHED;
import static com.sconnect.server.dao.edge.stats.CloudStatsKey.UPLINK_MSGS_TMP_FAILED;

@ScCoreComponent
@ConditionalOnProperty(prefix = "cloud.stats", name = "enabled", havingValue = "true", matchIfMissing = false)
@RequiredArgsConstructor
@Service
@Slf4j
public class CloudStatsService {

    private static final String CLOUD_EVENT_CONSUMER = "-cloud-event-consumer";
    private static final String CLOUD_EVENT_TS_CONSUMER = "-cloud-event-ts-consumer";

    private final TimeseriesService tsService;
    private final CloudStatsCounterService statsCounterService;
    private final TopicService topicService;
    private final EdgeSettingsService edgeSettingsService;
    private final CloudEventService cloudEventService;
    private final Optional<KafkaAdmin> kafkaAdmin;

    private TenantId tenantId;
    private EdgeId edgeId;

    @Value("${cloud.stats.ttl:30}")
    private int cloudStatsTtlDays;
    @Value("${cloud.stats.report-interval-millis:600000}")
    private long reportIntervalMillis;
    @Value("${service.type:monolith}")
    private String serviceType;

    @Scheduled(
            fixedDelayString = "${cloud.stats.report-interval-millis:600000}",
            initialDelayString = "${cloud.stats.report-interval-millis:600000}"
    )
    public void reportStats() {
        if (!initTenantIdAndEdgeId()) {
            return;
        }

        log.debug("Reporting cloud communication stats...");
        long ts = (System.currentTimeMillis() / reportIntervalMillis) * reportIntervalMillis;
        MsgCounters counters = statsCounterService.getCounter(tenantId);
        kafkaAdmin.ifPresent(this::prepareUplinkLag);

        List<TsKvEntry> statsEntries = List.of(
                entry(ts, UPLINK_MSGS_ADDED.getKey(), counters.getMsgsAdded().get()),
                entry(ts, UPLINK_MSGS_PUSHED.getKey(), counters.getMsgsPushed().get()),
                entry(ts, UPLINK_MSGS_PERMANENTLY_FAILED.getKey(), counters.getMsgsPermanentlyFailed().get()),
                entry(ts, UPLINK_MSGS_TMP_FAILED.getKey(), counters.getMsgsTmpFailed().get()),
                entry(ts, UPLINK_MSGS_LAG.getKey(), counters.getMsgsLag().get())
        );

        saveTs(ts, statsEntries);
    }

    private boolean initTenantIdAndEdgeId() {
        if (tenantId != null && edgeId != null) {
            return true;
        }
        try {
            EdgeSettings edgeSettings = edgeSettingsService.findEdgeSettings();
            if (edgeSettings == null) {
                log.warn("EdgeSettings not found, skipping stats reporting.");
                return false;
            }
            tenantId = TenantId.fromUUID(UUID.fromString(edgeSettings.getTenantId()));
            edgeId = new EdgeId(UUID.fromString(edgeSettings.getEdgeId()));
            return true;
        } catch (IllegalArgumentException e) {
            log.warn("Invalid UUID format in EdgeSettings, skipping stats reporting.", e);
            return false;
        }
    }

    private void prepareUplinkLag(KafkaAdmin kafkaAdmin) {
        String cloudEventConsumerGroupId = topicService.buildTopicName(serviceType + CLOUD_EVENT_CONSUMER);
        String cloudEventTsConsumerGroupId = topicService.buildTopicName(serviceType + CLOUD_EVENT_TS_CONSUMER);
        Set<String> groupIds = Set.of(cloudEventConsumerGroupId, cloudEventTsConsumerGroupId);

        Map<String, Long> groupIdToLag = kafkaAdmin.getTotalLagForGroupsBulk(groupIds);

        long lagCloudEvent = groupIdToLag.getOrDefault(cloudEventConsumerGroupId, 0L);
        long lagCloudEventTs = groupIdToLag.getOrDefault(cloudEventTsConsumerGroupId, 0L);

        statsCounterService.recordEvent(CloudStatsKey.UPLINK_MSGS_LAG, tenantId, lagCloudEvent + lagCloudEventTs);
    }

    private BasicTsKvEntry entry(long ts, String key, long value) {
        return new BasicTsKvEntry(ts, new LongDataEntry(key, value));
    }

    private void saveTs(long ts, List<TsKvEntry> statsEntries) {
        try {
            ObjectNode entityBody = buildStatsJson(ts, statsEntries);
            long telemetryTtlSeconds = TimeUnit.DAYS.toSeconds(cloudStatsTtlDays);
            tsService.save(tenantId, edgeId, statsEntries, telemetryTtlSeconds);

            CloudEvent cloudEvent = new CloudEvent(
                    tenantId,
                    EdgeEventActionType.TIMESERIES_UPDATED,
                    edgeId.getId(),
                    CloudEventType.EDGE,
                    entityBody,
                    null
            );

            ListenableFuture<Void> future = cloudEventService.saveTsKvAsync(cloudEvent);

            Futures.addCallback(future, new FutureCallback<>() {
                @Override
                public void onSuccess(Void result) {
                    log.trace("Successfully saved cloud event with stats: {}", statsEntries);
                }

                @Override
                public void onFailure(Throwable t) {
                    log.warn("Failed to save cloud event with stats: {}", statsEntries, t);
                }
            }, MoreExecutors.directExecutor());
        } finally {
            statsCounterService.clear();
        }
    }

    private ObjectNode buildStatsJson(long ts, List<TsKvEntry> statsEntries) {
        ObjectNode entityBody = JacksonUtil.newObjectNode();
        entityBody.put("ts", ts);
        ObjectNode data = JacksonUtil.newObjectNode();
        statsEntries.forEach(entry -> data.put(entry.getKey(), entry.getValueAsString()));
        entityBody.set("data", data);
        return entityBody;
    }

}
