// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.partition;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.stereotype.Service;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.QueueKey;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.util.AfterStartUp;
import com.sconnect.server.queue.util.ScCoreComponent;

@Slf4j
@ScCoreComponent
@Service
@RequiredArgsConstructor
public class ScCoreStartupService {

    private final PartitionService partitionService;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final ScClusterService clusterService;

    @AfterStartUp(order = AfterStartUp.STARTUP_SERVICE)
    public void onApplicationEvent(ApplicationReadyEvent event) {
        var myPartitions = partitionService.getMyPartitions(new QueueKey(ServiceType.SC_CORE));
        if (myPartitions != null && !myPartitions.isEmpty()) {
            TransportProtos.ToCoreNotificationMsg toCoreMsg = TransportProtos.ToCoreNotificationMsg.newBuilder()
                    .setCoreStartupMsg(TransportProtos.CoreStartupMsg.newBuilder()
                            .setServiceId(serviceInfoProvider.getServiceId()).addAllPartitions(myPartitions).build()).build();
            clusterService.broadcastToCore(toCoreMsg);
        }
    }

}
