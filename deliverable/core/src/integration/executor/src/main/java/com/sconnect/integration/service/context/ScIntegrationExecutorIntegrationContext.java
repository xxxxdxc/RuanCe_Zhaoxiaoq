// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service.context;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.protobuf.ByteString;
import io.netty.channel.EventLoopGroup;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.integration.api.IntegrationContext;
import com.sconnect.integration.api.IntegrationRateLimitService;
import com.sconnect.integration.api.IntegrationStatisticsService;
import com.sconnect.integration.api.converter.ConverterContext;
import com.sconnect.integration.api.data.DownLinkMsg;
import com.sconnect.integration.api.data.IntegrationDownlinkMsg;
import com.sconnect.integration.api.util.IntegrationMqttClientSettingsComponent;
import com.sconnect.integration.api.util.LogSettingsComponent;
import com.sconnect.integration.service.api.IntegrationApiService;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.JavaSerDesUtil;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.event.Event;
import com.sconnect.server.common.data.event.IntegrationDebugEvent;
import com.sconnect.server.common.data.event.RawDataEvent;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.gen.integration.AssetUplinkDataProto;
import com.sconnect.server.gen.integration.DeviceUplinkDataProto;
import com.sconnect.server.gen.integration.IntegrationInfoProto;
import com.sconnect.server.gen.integration.ScEventSource;
import com.sconnect.server.gen.integration.ScIntegrationEventProto;
import com.sconnect.server.service.integration.EventStorageService;

import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;

@Slf4j
public class ScIntegrationExecutorIntegrationContext implements IntegrationContext {

    private final String serviceId;
    private final IntegrationApiService apiService;
    private final IntegrationStatisticsService statisticsService;
    private final ScIntegrationExecutorContextComponent contextComponent;
    private final Integration configuration;
    private final IntegrationInfoProto integrationInfoProto;

    private final LogSettingsComponent logSettingsComponent;
    private final IntegrationMqttClientSettingsComponent integrationMqttClientSettingsComponent;

    private final EventStorageService eventStorageService;

    @Getter
    @Value("${integrations.init.connection_timeout_sec:10}")
    private int integrationConnectTimeoutSec;

    public ScIntegrationExecutorIntegrationContext(
            String serviceId,
            IntegrationApiService apiService,
            IntegrationStatisticsService statisticsService,
            ScIntegrationExecutorContextComponent contextComponent,
            LogSettingsComponent logSettingsComponent,
            IntegrationMqttClientSettingsComponent integrationMqttClientSettingsComponent,
            Integration configuration,
            EventStorageService eventStorageService
    ) {
        this.serviceId = serviceId;
        this.apiService = apiService;
        this.statisticsService = statisticsService;
        this.contextComponent = contextComponent;
        this.configuration = configuration;
        this.logSettingsComponent = logSettingsComponent;
        this.integrationMqttClientSettingsComponent = integrationMqttClientSettingsComponent;
        this.integrationInfoProto = ProtoUtils.toIntegrationInfoProto(configuration);
        this.eventStorageService = eventStorageService;
    }

    @Override
    public String getServiceId() {
        return serviceId;
    }

    @Override
    public ConverterContext getUplinkConverterContext() {
        return new ScIntegrationExecutorConverterContext(configuration.getDefaultConverterId(), ScEventSource.UPLINK_CONVERTER);
    }

    @Override
    public ConverterContext getDownlinkConverterContext() {
        return new ScIntegrationExecutorConverterContext(configuration.getDownlinkConverterId(), ScEventSource.DOWNLINK_CONVERTER);
    }

    @Override
    public void processUplinkData(DeviceUplinkDataProto uplinkData, IntegrationCallback<Void> callback) {
        log.trace("Received device uplink: {}", uplinkData);
        apiService.sendUplinkData(configuration, integrationInfoProto, uplinkData, callback);
    }

    @Override
    public void processUplinkData(AssetUplinkDataProto uplinkData, IntegrationCallback<Void> callback) {
        log.trace("Received asset uplink: {}", uplinkData);
        apiService.sendUplinkData(configuration, integrationInfoProto, uplinkData, callback);
    }

    @Override
    public void processCustomMsg(ScMsg msg, IntegrationCallback<Void> callback) {
        apiService.sendUplinkData(configuration, integrationInfoProto, msg, callback);
    }

    @Override
    public void saveEvent(IntegrationDebugEvent event, IntegrationCallback<Void> callback) {
        doSaveEvent(ScEventSource.INTEGRATION, configuration.getId(), event, null, callback);
    }

    @Override
    public void saveLifecycleEvent(ComponentLifecycleEvent lcEvent, Exception e) {
        eventStorageService.persistLifecycleEvent(configuration.getTenantId(), configuration.getId(), lcEvent, e);
    }

    @Override
    public void saveRawDataEvent(String deviceName, String type, String uid, JsonNode body, IntegrationCallback<Void> callback) {
        doSaveEvent(ScEventSource.DEVICE, configuration.getTenantId(), RawDataEvent.builder()
                .tenantId(configuration.getTenantId())
                .serviceId(getServiceId())
                .uuid(uid)
                .messageType(type)
                .message(body.toString())
                .build(), deviceName, callback);
    }

    @Override
    public EventLoopGroup getEventLoopGroup() {
        return contextComponent.getEventLoopGroup();
    }

    @Override
    public ScheduledExecutorService getScheduledExecutorService() {
        return contextComponent.getScheduledExecutorService();
    }

    @Override
    public void onUplinkMessageProcessed(boolean success) {
        if (configuration != null) {
            statisticsService.onUplinkMsg(configuration.getType(), success);
        }
    }

    @Override
    public void onDownlinkMessageProcessed(boolean success) {
        if (configuration != null) {
            statisticsService.onDownlinkMsg(configuration.getType(), success);
        }
    }

    @Override
    public Optional<IntegrationRateLimitService> getRateLimitService() {
        return Optional.of(contextComponent.getRateLimitService());
    }

    @Override
    public ExecutorService getExecutorService() {
        return contextComponent.getGeneralExecutorService();
    }

    @Override
    public ExecutorService getCallBackExecutorService() {
        return contextComponent.getCallBackExecutorService();
    }

    @Override
    public DownLinkMsg getDownlinkMsg(String deviceName) {
        Device device = contextComponent.findCachedDeviceByTenantIdAndName(configuration.getTenantId(), deviceName);
        if (device != null) {
            return contextComponent.getDownlinkCacheService().get(configuration.getId(), device.getId());
        } else {
            return null;
        }
    }

    @Override
    public DownLinkMsg putDownlinkMsg(IntegrationDownlinkMsg msg) {
        return contextComponent.getDownlinkCacheService().put(msg);
    }

    @Override
    public void removeDownlinkMsg(String deviceName) {
        Device device = contextComponent.findCachedDeviceByTenantIdAndName(configuration.getTenantId(), deviceName);
        if (device != null) {
            contextComponent.getDownlinkCacheService().remove(configuration.getId(), device.getId());
        }
    }

    @Override
    public boolean isClosed() {
        return false;
    }

    @Override
    public boolean isExceptionStackTraceEnabled() {
        return logSettingsComponent.isExceptionStackTraceEnabled();
    }

    private void doSaveEvent(ScEventSource scEventSource, EntityId entityId, Event event, String deviceName, IntegrationCallback<Void> callback) {
        var builder = ScIntegrationEventProto.newBuilder()
                .setSource(scEventSource)
                .setEvent(ByteString.copyFrom(JavaSerDesUtil.encode(event)));
        builder.setTenantIdMSB(configuration.getTenantId().getId().getMostSignificantBits());
        builder.setTenantIdLSB(configuration.getTenantId().getId().getLeastSignificantBits());
        if (event.getEntityId() != null) {
            builder.setEventSourceIdMSB(event.getEntityId().getMostSignificantBits());
            builder.setEventSourceIdLSB(event.getEntityId().getLeastSignificantBits());

        }
        if (StringUtils.isNotEmpty(deviceName)) {
            builder.setDeviceName(deviceName);
        }
        apiService.sendEventData(configuration.getTenantId(), entityId, builder.build(), callback);
    }

    @RequiredArgsConstructor
    private class ScIntegrationExecutorConverterContext implements ConverterContext {

        private final ConverterId converterId;
        private final ScEventSource eventSource;

        @Override
        public String getServiceId() {
            return serviceId;
        }

        @Override
        public void saveEvent(Event event, IntegrationCallback<Void> callback) {
            ScIntegrationExecutorIntegrationContext.this.doSaveEvent(eventSource, converterId, event, null, callback);
        }

        @Override
        public Optional<IntegrationRateLimitService> getRateLimitService() {
            return Optional.of(contextComponent.getRateLimitService());
        }

    }

    @Override
    public int getMqttClientRetransmissionMaxAttempts() {
        return integrationMqttClientSettingsComponent.getRetransmissionMaxAttempts();
    }

    @Override
    public long getMqttClientRetransmissionInitialDelayMillis() {
        return integrationMqttClientSettingsComponent.getRetransmissionInitialDelayMillis();
    }

    @Override
    public double getMqttClientRetransmissionJitterFactor() {
        return integrationMqttClientSettingsComponent.getRetransmissionJitterFactor();
    }

    @Override
    public int getBackPressureHighWatermark() {
        return integrationMqttClientSettingsComponent.getBackPressureHighWatermark();
    }

    @Override
    public int getBackPressureLowWatermark() {
        return integrationMqttClientSettingsComponent.getBackPressureLowWatermark();
    }

}
