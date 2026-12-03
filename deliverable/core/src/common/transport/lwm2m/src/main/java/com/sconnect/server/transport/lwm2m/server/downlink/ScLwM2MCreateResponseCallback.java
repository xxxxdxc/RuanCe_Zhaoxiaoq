// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import org.eclipse.leshan.core.request.CreateRequest;
import org.eclipse.leshan.core.response.CreateResponse;
import com.sconnect.server.transport.lwm2m.server.client.LwM2mClient;
import com.sconnect.server.transport.lwm2m.server.log.LwM2MTelemetryLogService;
import com.sconnect.server.transport.lwm2m.server.uplink.LwM2mUplinkMsgHandler;

public class ScLwM2MCreateResponseCallback extends ScLwM2MUplinkTargetedCallback<CreateRequest, CreateResponse> {

    public ScLwM2MCreateResponseCallback(LwM2mUplinkMsgHandler handler, LwM2MTelemetryLogService logService, LwM2mClient client, String targetId) {
        super(handler, logService, client, targetId);
    }

    @Override
    public void onSuccess(CreateRequest request, CreateResponse response) {
        super.onSuccess(request, response);
        handler.onCreatebjectInstancesResponseOk(client, versionedId, request);
    }

}
