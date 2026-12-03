// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.AbstractIntegration;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.gen.integration.AssetUplinkDataProto;
import com.sconnect.server.gen.integration.DeviceUplinkDataProto;
import com.sconnect.server.gen.integration.EntityViewDataProto;
import com.sconnect.server.gen.integration.ScIntegrationEventProto;
import com.sconnect.server.gen.integration.ScIntegrationTsDataProto;
import com.sconnect.server.gen.transport.TransportProtos.DeviceActivityProto;
import com.sconnect.server.gen.transport.TransportProtos.PostAttributeMsg;
import com.sconnect.server.gen.transport.TransportProtos.PostTelemetryMsg;
import com.sconnect.server.gen.transport.TransportProtos.SessionInfoProto;

import java.util.UUID;

public interface PlatformIntegrationService {

    Runnable processUplinkData(AbstractIntegration info, DeviceUplinkDataProto data, IntegrationCallback<Void> callback);

    Runnable processUplinkData(AbstractIntegration info, UUID sessionId, DeviceUplinkDataProto data, IntegrationCallback<Void> callback);

    Runnable processUplinkData(AbstractIntegration info, AssetUplinkDataProto data, IntegrationCallback<Void> callback);

    Runnable processUplinkData(AbstractIntegration info, EntityViewDataProto data, IntegrationCallback<Void> callback);

    void processUplinkData(AbstractIntegration info, ScMsg data, IntegrationApiCallback callback);

    void processUplinkData(ScIntegrationEventProto data, IntegrationApiCallback callback);

    void processUplinkData(ScIntegrationTsDataProto data, IntegrationApiCallback callback);

    void processDeviceActivityData(DeviceActivityProto data, IntegrationApiCallback callback);

    void process(SessionInfoProto sessionInfo, PostTelemetryMsg msg, IntegrationCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, PostAttributeMsg msg, IntegrationCallback<Void> callback);

    void process(TenantId tenantId, ScMsg scMsg, IntegrationCallback<Void> callback);

    Device processGetOrCreateDevice(AbstractIntegration integration, String name, String type, String label, String customerName, String groupName);

    Asset processGetOrCreateAsset(AbstractIntegration integration, String name, String type, String label, String customerName, String groupName);

}
