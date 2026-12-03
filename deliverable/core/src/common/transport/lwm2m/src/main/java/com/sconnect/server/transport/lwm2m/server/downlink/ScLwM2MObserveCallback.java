// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.leshan.core.request.ObserveRequest;
import org.eclipse.leshan.core.response.ObserveResponse;
import com.sconnect.server.transport.lwm2m.server.client.LwM2mClient;
import com.sconnect.server.transport.lwm2m.server.log.LwM2MTelemetryLogService;
import com.sconnect.server.transport.lwm2m.server.uplink.LwM2mUplinkMsgHandler;

@Slf4j
public class ScLwM2MObserveCallback extends ScLwM2MUplinkTargetedCallback<ObserveRequest, ObserveResponse> {

    public ScLwM2MObserveCallback(LwM2mUplinkMsgHandler handler, LwM2MTelemetryLogService logService, LwM2mClient client, String targetId) {
        super(handler, logService, client, targetId);
    }

    @Override
    public void onSuccess(ObserveRequest request, ObserveResponse response) {
        super.onSuccess(request, response);
        handler.onUpdateValueAfterReadResponse(client.getRegistration(), versionedId, response);
    }
}
