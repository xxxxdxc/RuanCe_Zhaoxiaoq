// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.consumer;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.gen.transport.TransportProtos.ToScReportNotificationMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.common.consumer.QueueConsumerManager;
import com.sconnect.server.queue.provider.ScReportQueueFactory;
import com.sconnect.server.queue.util.AfterStartUp;
import com.sconnect.server.queue.util.ScReportComponent;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@ScReportComponent
@Service
@RequiredArgsConstructor
@Slf4j
public class ScReportConsumerService {

    private final ScReportQueueFactory queueFactory;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${queue.report.poll_interval:125}")
    private int pollInterval;

    private final ExecutorService consumersExecutor = Executors.newCachedThreadPool(SconnectThreadFactory.forName("sc-report-consumer"));
    private QueueConsumerManager<ScProtoQueueMsg<ToScReportNotificationMsg>> notificationsConsumer;

    @PostConstruct
    private void init() {
        notificationsConsumer = QueueConsumerManager.<ScProtoQueueMsg<ToScReportNotificationMsg>>builder()
                .name("SConnect Report notifications")
                .threadPrefix("notifications")
                .msgPackProcessor(this::processNotificationMsgs)
                .pollInterval(pollInterval)
                .consumerCreator(queueFactory::createScReportNotificationsConsumer)
                .consumerExecutor(consumersExecutor)
                .build();
    }

    @AfterStartUp(order = AfterStartUp.REGULAR_SERVICE)
    public void onApplicationEvent() {
        notificationsConsumer.subscribe();
        notificationsConsumer.launch();
    }

    private void processNotificationMsgs(List<ScProtoQueueMsg<ToScReportNotificationMsg>> msgs, ScQueueConsumer<ScProtoQueueMsg<ToScReportNotificationMsg>> consumer) {
        for (ScProtoQueueMsg<ToScReportNotificationMsg> queueMsg : msgs) {
            try {
                ToScReportNotificationMsg msg = queueMsg.getValue();
                if (msg.hasComponentLifecycleMsg()) {
                    ComponentLifecycleMsg componentLifecycleMsg = ProtoUtils.fromProto(msg.getComponentLifecycleMsg());
                    eventPublisher.publishEvent(componentLifecycleMsg);
                }
            } catch (Throwable e) {
                log.error("Failed to process notification msg: {}", queueMsg, e);
            }
        }
    }

    @PreDestroy
    private void destroy() {
        if (notificationsConsumer != null) {
            notificationsConsumer.stop();
        }
        consumersExecutor.shutdownNow();
    }

}
