// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink.composite;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.transport.lwm2m.server.client.LwM2mClient;
import com.sconnect.server.transport.lwm2m.server.downlink.AbstractScLwM2MRequestCallback;
import com.sconnect.server.transport.lwm2m.server.log.LwM2MTelemetryLogService;

import static com.sconnect.server.transport.lwm2m.utils.LwM2MTransportUtil.LOG_LWM2M_INFO;

@Slf4j
public class ScLwM2MCancelObserveCompositeCallback extends AbstractScLwM2MRequestCallback<ScLwM2MCancelObserveCompositeRequest, Integer> {

    private final String [] versionedIds;

    public ScLwM2MCancelObserveCompositeCallback(LwM2MTelemetryLogService logService, LwM2mClient client, String [] versionedIds) {
        super(logService, client);
        this.versionedIds = versionedIds;
    }

    @Override
    public void onSuccess(ScLwM2MCancelObserveCompositeRequest request, Integer canceledSubscriptionsCount) {
        log.trace("[{}] Cancel composite observation of [{}] successful: {}", client.getEndpoint(),  this.versionedIds, canceledSubscriptionsCount);
        logService.log(client, String.format("[%s]: Cancel Composite Observe for [%s] successful. Result: [%s]", LOG_LWM2M_INFO, this.versionedIds, canceledSubscriptionsCount));
    }
}
