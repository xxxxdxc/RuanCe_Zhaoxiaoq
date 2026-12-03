// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.integration.service.api.IntegrationApiService;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.discovery.QueueRoutingInfo;
import com.sconnect.server.queue.discovery.QueueRoutingInfoService;

import java.util.List;

@Service
public class IntegrationQueueRoutingInfoService implements QueueRoutingInfoService {

    private final IntegrationApiService integrationApiService;

    public IntegrationQueueRoutingInfoService(@Lazy IntegrationApiService integrationApiService) {
        this.integrationApiService = integrationApiService;
    }

    @Override
    public List<QueueRoutingInfo> getAllQueuesRoutingInfo() {
        TransportProtos.GetAllQueueRoutingInfoRequestMsg msg = TransportProtos.GetAllQueueRoutingInfoRequestMsg.newBuilder().build();
        return integrationApiService.getQueueRoutingInfo(msg).stream().map(QueueRoutingInfo::new).toList();
    }

}
