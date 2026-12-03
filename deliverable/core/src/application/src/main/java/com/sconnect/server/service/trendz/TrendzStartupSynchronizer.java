// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.trendz;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.SconnectThreadFactory;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.dao.trendz.TrendzSyncService;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.util.AfterStartUp;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Component
@ScCoreComponent
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "trendz", name = "enabled", havingValue = "true")
public class TrendzStartupSynchronizer {

    private final TrendzSyncService trendzSyncService;
    private final PartitionService partitionService;

    @AfterStartUp(order = AfterStartUp.REGULAR_SERVICE)
    private void startSyncProcess() {
        if (!partitionService.isSystemPartitionMine(ServiceType.SC_CORE)) {
            return;
        }
        ExecutorService executor = Executors.newSingleThreadExecutor(SconnectThreadFactory.forName("trendz-startup-sync"));
        executor.submit(() -> {
            try {
                trendzSyncService.performSyncIfNeeded();
            } catch (Exception e) {
                log.error("Failed to perform Trendz startup synchronization", e);
            } finally {
                executor.shutdown();
            }
        });
    }
}
