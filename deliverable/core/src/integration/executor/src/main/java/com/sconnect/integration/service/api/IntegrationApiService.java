// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service.api;

import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.gen.integration.AssetUplinkDataProto;
import com.sconnect.server.gen.integration.DeviceUplinkDataProto;
import com.sconnect.server.gen.integration.IntegrationInfoProto;
import com.sconnect.server.gen.integration.ScIntegrationEventProto;
import com.sconnect.server.gen.integration.ScIntegrationTsDataProto;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.DeviceActivityProto;
import com.sconnect.server.gen.transport.TransportProtos.GetQueueRoutingInfoResponseMsg;

import java.util.List;

public interface IntegrationApiService {

    void sendUplinkData(Integration integration, IntegrationInfoProto integrationInfoProto, DeviceUplinkDataProto data, IntegrationCallback<Void> callback);

    void sendUplinkData(Integration integration, IntegrationInfoProto integrationInfoProto, AssetUplinkDataProto data, IntegrationCallback<Void> callback);

    void sendUplinkData(Integration integration, IntegrationInfoProto integrationInfoProto, ScMsg data, IntegrationCallback<Void> callback);

    void sendEventData(TenantId tenantId, EntityId entityId, ScIntegrationEventProto data, IntegrationCallback<Void> callback);

    void sendTsData(TenantId tenantId, EntityId id, ScIntegrationTsDataProto tsData, IntegrationCallback<Void> callback);

    void sendDeviceActivityData(Integration integration, IntegrationInfoProto proto, DeviceActivityProto data, IntegrationCallback<Void> callback);

    List<GetQueueRoutingInfoResponseMsg> getQueueRoutingInfo(TransportProtos.GetAllQueueRoutingInfoRequestMsg msg);

}
