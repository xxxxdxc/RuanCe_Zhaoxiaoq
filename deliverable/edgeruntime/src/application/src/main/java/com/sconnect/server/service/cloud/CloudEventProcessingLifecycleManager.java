// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import com.sconnect.server.dao.eventsourcing.GrpcConnectionEstablishedEvent;
import com.sconnect.server.dao.eventsourcing.StopCloudEventProcessingEvent;
import com.sconnect.server.service.cloud.event.runner.CloudEventUplinkProcessingRunner;
import com.sconnect.server.service.cloud.event.sender.CloudEventUplinkSender;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CloudEventProcessingLifecycleManager {

    private final CloudEventUplinkProcessingRunner cloudEventUplinkProcessingRunner;
    private final List<CloudEventUplinkSender> cloudEventUplinkSenders;

    @EventListener(GrpcConnectionEstablishedEvent.class)
    public void handleConnectionEvent() {
        cloudEventUplinkSenders.forEach(CloudEventUplinkSender::init);
        cloudEventUplinkProcessingRunner.init();
    }

    @EventListener(StopCloudEventProcessingEvent.class)
    public void handleStopEvent() {
        cloudEventUplinkProcessingRunner.shutdown();
        cloudEventUplinkSenders.forEach(CloudEventUplinkSender::shutdown);
    }
}
