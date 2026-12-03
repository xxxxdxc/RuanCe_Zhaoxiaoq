// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink.composite;

import org.eclipse.leshan.core.request.WriteCompositeRequest;
import org.eclipse.leshan.core.response.WriteCompositeResponse;
import com.sconnect.server.transport.lwm2m.server.client.LwM2mClient;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MUplinkTargetedCallback;
import com.sconnect.server.transport.lwm2m.server.log.LwM2MTelemetryLogService;
import com.sconnect.server.transport.lwm2m.server.uplink.LwM2mUplinkMsgHandler;

public class ScLwM2MWriteResponseCompositeCallback extends ScLwM2MUplinkTargetedCallback<WriteCompositeRequest, WriteCompositeResponse> {

    public ScLwM2MWriteResponseCompositeCallback(LwM2mUplinkMsgHandler handler, LwM2MTelemetryLogService logService, LwM2mClient client, String targetId) {
        super(handler, logService, client, targetId);
    }

    @Override
    public void onSuccess(WriteCompositeRequest request, WriteCompositeResponse response) {
        super.onSuccess(request, response);
        handler.onWriteCompositeResponseOk(client, request, response.getCode().getCode());
    }

}
