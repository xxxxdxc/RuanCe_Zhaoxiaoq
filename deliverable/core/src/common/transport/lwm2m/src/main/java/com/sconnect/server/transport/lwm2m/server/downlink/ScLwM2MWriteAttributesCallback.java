// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import org.eclipse.leshan.core.request.WriteAttributesRequest;
import org.eclipse.leshan.core.response.WriteAttributesResponse;
import com.sconnect.server.transport.lwm2m.server.client.LwM2mClient;
import com.sconnect.server.transport.lwm2m.server.log.LwM2MTelemetryLogService;

public class ScLwM2MWriteAttributesCallback extends ScLwM2MTargetedCallback<WriteAttributesRequest, WriteAttributesResponse> {

    public ScLwM2MWriteAttributesCallback(LwM2MTelemetryLogService logService, LwM2mClient client, String targetId) {
        super(logService, client, targetId);
    }

}
