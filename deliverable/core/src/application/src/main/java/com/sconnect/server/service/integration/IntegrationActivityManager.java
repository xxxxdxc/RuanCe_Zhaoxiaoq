// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.transport.activity.AbstractActivityManager;
import com.sconnect.server.common.transport.activity.ActivityReportCallback;
import com.sconnect.server.common.transport.activity.ActivityState;
import com.sconnect.server.common.transport.activity.strategy.ActivityStrategy;
import com.sconnect.server.common.transport.activity.strategy.ActivityStrategyType;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;

@Slf4j
public abstract class IntegrationActivityManager extends AbstractActivityManager<IntegrationActivityKey, Void> {

    @Autowired
    protected PartitionService partitionService;

    @Autowired
    @Lazy
    protected ScQueueProducerProvider producerProvider;

    protected ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCoreMsg>> scCoreMsgProducer;

    @Value("${integrations.activity.reporting_period:3000}")
    private long reportingPeriodMillis;

    @Value("${integrations.activity.reporting_strategy:LAST}")
    private ActivityStrategyType reportingStrategyType;

    @PostConstruct
    public void init() {
        super.init();
        scCoreMsgProducer = producerProvider.getScCoreMsgProducer();
    }

    @Override
    protected long getReportingPeriodMillis() {
        return reportingPeriodMillis;
    }

    @Override
    protected ActivityStrategy getStrategy() {
        return reportingStrategyType.toStrategy();
    }

    @Override
    protected ActivityState<Void> updateState(IntegrationActivityKey key, ActivityState<Void> state) {
        return state;
    }

    @Override
    protected boolean hasExpired(long lastRecordedTime) {
        return (getCurrentTimeMillis() - reportingPeriodMillis) > lastRecordedTime;
    }

    @Override
    protected void onStateExpiry(IntegrationActivityKey key, Void currentMetadata) {
    }

    @Override
    protected void reportActivity(IntegrationActivityKey key, Void metadata, long timeToReport, ActivityReportCallback<IntegrationActivityKey> callback) {
        var tenantId = key.getTenantId();
        var deviceId = key.getDeviceId();
        log.debug("[{}][{}] Reporting activity state. Time to report: [{}].", tenantId.getId(), deviceId.getId(), timeToReport);
        TransportProtos.ToCoreMsg toCoreMsg = buildActivityMsg(tenantId, deviceId, timeToReport);
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, tenantId, deviceId);
        scCoreMsgProducer.send(tpi, new ScProtoQueueMsg<>(deviceId.getId(), toCoreMsg), new ScQueueCallback() {
            @Override
            public void onSuccess(ScQueueMsgMetadata msgAcknowledged) {
                callback.onSuccess(key, timeToReport);
            }

            @Override
            public void onFailure(Throwable t) {
                callback.onFailure(key, t);
            }
        });
    }

    private TransportProtos.ToCoreMsg buildActivityMsg(TenantId tenantId, DeviceId deviceId, long lastActivityTime) {
        var tenantUuid = tenantId.getId();
        var deviceUuid = deviceId.getId();
        TransportProtos.DeviceActivityProto deviceActivityMsg = TransportProtos.DeviceActivityProto.newBuilder()
                .setTenantIdMSB(tenantUuid.getMostSignificantBits())
                .setTenantIdLSB(tenantUuid.getLeastSignificantBits())
                .setDeviceIdMSB(deviceUuid.getMostSignificantBits())
                .setDeviceIdLSB(deviceUuid.getLeastSignificantBits())
                .setLastActivityTime(lastActivityTime)
                .build();
        return TransportProtos.ToCoreMsg.newBuilder()
                .setDeviceActivityMsg(deviceActivityMsg)
                .build();
    }

    protected long getCurrentTimeMillis() {
        return System.currentTimeMillis();
    }

}
