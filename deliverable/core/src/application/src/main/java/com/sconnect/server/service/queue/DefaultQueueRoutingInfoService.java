// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import com.sconnect.server.dao.queue.QueueService;
import com.sconnect.server.queue.discovery.QueueRoutingInfo;
import com.sconnect.server.queue.discovery.QueueRoutingInfoService;

import java.util.List;
import java.util.stream.Collectors;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Slf4j
@Service
@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' || '${service.type:null}'=='" + ScServiceTypes.CORE + "' || '${service.type:null}'=='" + ScServiceTypes.RULE_ENGINE + "'")
public class DefaultQueueRoutingInfoService implements QueueRoutingInfoService {

    private final QueueService queueService;

    public DefaultQueueRoutingInfoService(QueueService queueService) {
        this.queueService = queueService;
    }

    @Override
    public List<QueueRoutingInfo> getAllQueuesRoutingInfo() {
        return queueService.findAllQueues().stream().map(QueueRoutingInfo::new).collect(Collectors.toList());
    }

}
