// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.gen.transport.TransportProtos.IntegrationDownlinkMsgProto;

public interface ScIntegrationDownlinkService {

    void onRuleEngineDownlinkMsg(TenantId tenantId, IntegrationId integrationId, IntegrationDownlinkMsgProto downlinkMsgProto, ScCallback scQueueCallback);

    void onDownlinkToRemoteIntegrationMsg(IntegrationDownlinkMsgProto integrationDownlinkMsg, ScCallback callback);
}
