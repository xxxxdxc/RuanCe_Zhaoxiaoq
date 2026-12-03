// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.transport.TransportService;
import com.sconnect.server.gen.transport.TransportProtos.GetAllQueueRoutingInfoRequestMsg;
import com.sconnect.server.queue.discovery.QueueRoutingInfo;
import com.sconnect.server.queue.discovery.QueueRoutingInfoService;

import java.util.List;
import java.util.stream.Collectors;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Slf4j
@Service
@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.TRANSPORT + "'")
public class TransportQueueRoutingInfoService implements QueueRoutingInfoService {

    private final TransportService transportService;

    public TransportQueueRoutingInfoService(@Lazy TransportService transportService) {
        this.transportService = transportService;
    }

    @Override
    public List<QueueRoutingInfo> getAllQueuesRoutingInfo() {
        GetAllQueueRoutingInfoRequestMsg msg = GetAllQueueRoutingInfoRequestMsg.newBuilder().build();
        return transportService.getQueueRoutingInfo(msg).stream().map(QueueRoutingInfo::new).collect(Collectors.toList());
    }
}
