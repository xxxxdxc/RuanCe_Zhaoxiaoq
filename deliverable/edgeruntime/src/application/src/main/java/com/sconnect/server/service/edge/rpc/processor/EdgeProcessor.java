// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;
import com.sconnect.server.gen.edge.v1.EdgeVersion;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.gen.transport.TransportProtos;

public interface EdgeProcessor {

    ListenableFuture<Void> processEntityNotification(TenantId tenantId, TransportProtos.EdgeNotificationMsgProto msg);

    default DownlinkMsg convertEdgeEventToDownlink(EdgeEvent edgeEvent, EdgeVersion edgeVersion) {
        return null;
    }

    default EdgeEventType getEdgeEventType() {
        return null;
    }

    // Edge-only:
    default UplinkMsg convertCloudEventToUplink(CloudEvent cloudEvent) {
        return null;
    }

    default CloudEventType getCloudEventType() {
        return null;
    }
    // ... Edge

}
