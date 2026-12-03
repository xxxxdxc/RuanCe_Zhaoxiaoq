// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.queue.provider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.memory.InMemoryStorage;
import com.sconnect.server.queue.memory.InMemoryScQueueConsumer;
import com.sconnect.server.queue.util.ScReportComponent;

@Component
@ScReportComponent
@ConditionalOnExpression("'${queue.type:null}'=='in-memory'")
@Slf4j
@RequiredArgsConstructor
public class InMemoryScReportQueueFactory implements ScReportQueueFactory {

    private final InMemoryStorage storage;
    private final TopicService topicService;
    private final ScServiceInfoProvider serviceInfoProvider;

    @Override
    public ScQueueConsumer<ScProtoQueueMsg<TransportProtos.ToScReportNotificationMsg>> createScReportNotificationsConsumer() {
        return new InMemoryScQueueConsumer<>(storage, topicService.getNotificationsTopic(ServiceType.SC_REPORT, serviceInfoProvider.getServiceId()).getFullTopicName());
    }

}
